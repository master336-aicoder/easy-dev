package com.lc.model.entity;

import com.lc.common.api.ErrorCode;
import com.lc.common.context.UserContext;
import com.lc.common.exception.BizException;
import com.lc.model.security.AdminGuard;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** 实体发布：把元数据兑现成真实业务表。 */
@Service
public class ReleaseService {

    private final EntityMapper entityMapper;
    private final ReleaseMapper releaseMapper;
    private final DdlGenerator ddlGenerator;
    private final JdbcTemplate jdbcTemplate;
    private final AdminGuard adminGuard;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ReleaseService(EntityMapper entityMapper, ReleaseMapper releaseMapper,
                          DdlGenerator ddlGenerator, JdbcTemplate jdbcTemplate,
                          AdminGuard adminGuard) {
        this.entityMapper = entityMapper;
        this.releaseMapper = releaseMapper;
        this.ddlGenerator = ddlGenerator;
        this.jdbcTemplate = jdbcTemplate;
        this.adminGuard = adminGuard;
    }

    /** 发布结果：变更类型 + 执行的 DDL + 版本号。 */
    public record PublishResult(int version, String changeType, String tableName, List<String> statements) {
    }

    @Transactional
    public PublishResult publish(Long entityId) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        Long userId = UserContext.require().userId();

        EntityRow row = entityMapper.findById(tenantId, entityId);
        if (row == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "实体不存在");
        }
        if (row.status() != null && row.status() == 0) {
            throw new BizException(ErrorCode.BIZ_ERROR, "实体已停用，不能发布");
        }
        List<FieldRow> fields = entityMapper.listFields(entityId);
        if (fields.isEmpty()) {
            throw new BizException(ErrorCode.BIZ_ERROR, "实体还没有字段，无法建表");
        }
        EntityDetail detail = new EntityDetail();
        detail.setId(row.id());
        detail.setAppId(row.appId());
        detail.setCode(row.code());
        detail.setName(row.name());
        detail.setTableName(row.tableName());
        detail.setPkStrategy(row.pkStrategy());
        detail.setFields(fields);

        List<DdlGenerator.Column> expected = ddlGenerator.expectedColumns(detail);
        List<String> statements = new ArrayList<>();
        String changeType;

        if (!tableExists(detail.getTableName())) {
            statements.add(ddlGenerator.createTable(detail, expected));
            changeType = "CREATE";
        } else {
            Set<String> existing = existingColumns(detail.getTableName());
            Map<String, DdlGenerator.Column> missing = new LinkedHashMap<>();
            for (DdlGenerator.Column c : expected) {
                if (!existing.contains(c.name().toLowerCase())) {
                    missing.put(c.name(), c);
                }
            }
            if (missing.isEmpty()) {
                changeType = "NONE";
            } else {
                statements.addAll(ddlGenerator.addColumns(detail.getTableName(), new ArrayList<>(missing.values())));
                changeType = "ALTER";
            }
        }

        for (String sql : statements) {
            jdbcTemplate.execute(sql);
        }

        int version = releaseMapper.maxVersion(tenantId, entityId) + 1;
        ReleaseCommand cmd = new ReleaseCommand();
        cmd.setTenantId(tenantId);
        cmd.setAppId(row.appId());
        cmd.setEntityId(entityId);
        cmd.setVersion(version);
        cmd.setTableName(detail.getTableName());
        cmd.setChangeType(changeType);
        cmd.setDdlText(String.join(";\n\n", statements));
        cmd.setFieldSnapshot(snapshot(fields));
        cmd.setCreatedBy(userId);
        releaseMapper.insert(cmd);

        return new PublishResult(version, changeType, detail.getTableName(), statements);
    }

    public List<ReleaseRow> history(Long entityId) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        if (entityMapper.findById(tenantId, entityId) == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "实体不存在");
        }
        return releaseMapper.listByEntity(tenantId, entityId);
    }

    /** 预览 DDL，不执行、不落库。 */
    public Preview preview(Long entityId) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        EntityRow row = entityMapper.findById(tenantId, entityId);
        if (row == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "实体不存在");
        }
        EntityDetail detail = new EntityDetail();
        detail.setId(row.id());
        detail.setName(row.name());
        detail.setTableName(row.tableName());
        detail.setPkStrategy(row.pkStrategy());
        detail.setFields(entityMapper.listFields(entityId));

        List<DdlGenerator.Column> expected = ddlGenerator.expectedColumns(detail);
        if (!tableExists(detail.getTableName())) {
            return new Preview("CREATE", ddlGenerator.createTable(detail, expected));
        }
        Set<String> existing = existingColumns(detail.getTableName());
        List<DdlGenerator.Column> missing = expected.stream()
                .filter(c -> !existing.contains(c.name().toLowerCase()))
                .collect(Collectors.toList());
        if (missing.isEmpty()) {
            return new Preview("NONE", "-- 表结构与元数据一致，无需变更");
        }
        return new Preview("ALTER", String.join(";\n\n",
                ddlGenerator.addColumns(detail.getTableName(), missing)));
    }

    public record Preview(String changeType, String ddl) {
    }

    /** 物理列快照：类型与可空性。 */
    private record PhysicalColumn(String name, String type, boolean notNull) {
    }

    /** 单列结构差异，action 为 ADD / MODIFY / KEEP。 */
    public record ColumnChange(String column, String currentDefinition, String targetDefinition,
                               String action, String note) {
    }

    /** 结构变更计划：预览与执行共用同一份计算。 */
    public record StructurePlan(Long entityId, String entityCode, String tableName, boolean tableExists,
                                boolean upToDate, int addCount, int modifyCount, int extraCount,
                                List<ColumnChange> changes, List<String> statements) {
    }

    /** 预览「元数据 -> 物理表」的结构差异，不执行。 */
    public StructurePlan planStructure(Long entityId) {
        adminGuard.requireAdmin();
        EntityDetail detail = requireDetail(UserContext.tenantId(), entityId);
        List<DdlGenerator.Column> expected = ddlGenerator.expectedColumns(detail);
        if (!tableExists(detail.getTableName())) {
            return new StructurePlan(entityId, detail.getCode(), detail.getTableName(), false,
                    false, 0, 0, 0, List.of(), List.of());
        }
        Map<String, PhysicalColumn> physical = physicalColumns(detail.getTableName());
        Map<String, Boolean> expectedNames = new LinkedHashMap<>();
        List<ColumnChange> changes = new ArrayList<>();
        List<String> statements = new ArrayList<>();
        int addCount = 0;
        int modifyCount = 0;
        for (DdlGenerator.Column c : expected) {
            expectedNames.put(c.name().toLowerCase(Locale.ROOT), Boolean.TRUE);
            PhysicalColumn p = physical.get(c.name().toLowerCase(Locale.ROOT));
            String targetType = DdlGenerator.typeOnly(c.definition());
            boolean targetRequired = DdlGenerator.required(c.definition());
            if (p == null) {
                changes.add(new ColumnChange(c.name(), null, c.definition(), "ADD", "物理表缺少该列"));
                statements.addAll(ddlGenerator.addColumns(detail.getTableName(), List.of(c)));
                addCount++;
                continue;
            }
            String currentDefinition = p.type() + (p.notNull() ? " NOT NULL" : " NULL");
            boolean typeSame = p.type().equalsIgnoreCase(targetType);
            boolean nullSame = p.notNull() == targetRequired;
            if (typeSame && nullSame) {
                continue;
            }
            changes.add(new ColumnChange(c.name(), currentDefinition, c.definition(), "MODIFY",
                    typeSame ? "可空性不一致" : "类型/长度不一致"));
            statements.add(ddlGenerator.modifyColumn(detail.getTableName(), c));
            modifyCount++;
        }
        int extraCount = 0;
        for (PhysicalColumn p : physical.values()) {
            if (expectedNames.containsKey(p.name().toLowerCase(Locale.ROOT))) {
                continue;
            }
            extraCount++;
            changes.add(new ColumnChange(p.name(), p.type() + (p.notNull() ? " NOT NULL" : " NULL"),
                    null, "KEEP", "元数据已下线，物理列按「只加不删」保留"));
        }
        return new StructurePlan(entityId, detail.getCode(), detail.getTableName(), true,
                statements.isEmpty(), addCount, modifyCount, extraCount, changes, statements);
    }

    /** 执行结构变更：把「已审批并保存」的元数据真正 ALTER 到物理列。 */
    @Transactional
    public PublishResult applyStructure(Long entityId) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        Long userId = UserContext.require().userId();
        EntityRow row = entityMapper.findById(tenantId, entityId);
        if (row == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "实体不存在");
        }
        if (row.status() != null && row.status() == 0) {
            throw new BizException(ErrorCode.BIZ_ERROR, "实体已停用，不能应用结构变更");
        }
        StructurePlan plan = planStructure(entityId);
        if (!plan.tableExists()) {
            throw new BizException(ErrorCode.BIZ_ERROR, "物理表尚未创建，请先执行发布");
        }
        if (plan.upToDate()) {
            throw new BizException(ErrorCode.BIZ_ERROR, "物理表结构与元数据一致，无需变更");
        }
        for (String sql : plan.statements()) {
            jdbcTemplate.execute(sql);
        }
        List<FieldRow> fields = entityMapper.listFields(entityId);
        int version = releaseMapper.maxVersion(tenantId, entityId) + 1;
        ReleaseCommand cmd = new ReleaseCommand();
        cmd.setTenantId(tenantId);
        cmd.setAppId(row.appId());
        cmd.setEntityId(entityId);
        cmd.setVersion(version);
        cmd.setTableName(plan.tableName());
        cmd.setChangeType("STRUCT");
        cmd.setDdlText(String.join(";\n\n", plan.statements()));
        cmd.setFieldSnapshot(snapshot(fields));
        cmd.setCreatedBy(userId);
        releaseMapper.insert(cmd);
        return new PublishResult(version, "STRUCT", plan.tableName(), plan.statements());
    }

    private EntityDetail requireDetail(Long tenantId, Long entityId) {
        EntityRow row = entityMapper.findById(tenantId, entityId);
        if (row == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "实体不存在");
        }
        EntityDetail detail = new EntityDetail();
        detail.setId(row.id());
        detail.setAppId(row.appId());
        detail.setCode(row.code());
        detail.setName(row.name());
        detail.setTableName(row.tableName());
        detail.setPkStrategy(row.pkStrategy());
        detail.setFields(entityMapper.listFields(entityId));
        return detail;
    }

    private Map<String, PhysicalColumn> physicalColumns(String tableName) {
        Map<String, PhysicalColumn> map = new LinkedHashMap<>();
        jdbcTemplate.query(
                "SELECT column_name, column_type, is_nullable FROM information_schema.columns "
                        + "WHERE table_schema = DATABASE() AND table_name = ? ORDER BY ordinal_position",
                rs -> {
                    map.put(rs.getString("column_name").toLowerCase(Locale.ROOT),
                            new PhysicalColumn(rs.getString("column_name"),
                                    rs.getString("column_type"),
                                    "NO".equalsIgnoreCase(rs.getString("is_nullable"))));
                }, tableName);
        return map;
    }

    /** 字段结构快照：{字段编码: 结构指纹}，发布时落盘，后续据此判定「已发布字段」被改/被删。 */
    private String snapshot(List<FieldRow> fields) {
        ObjectNode root = objectMapper.createObjectNode();
        for (FieldRow f : fields) {
            root.put(f.getCode(), com.lc.model.review.FieldReviewService.fingerprint(
                    f.getDataType(), f.getLength(), f.getScale(), f.getRequired(),
                    f.getUniqueFlag(), f.getDefaultValue()));
        }
        return root.toString();
    }

    private boolean tableExists(String tableName) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = ?",
                Integer.class, tableName);
        return count != null && count > 0;
    }

    private Set<String> existingColumns(String tableName) {
        List<String> names = jdbcTemplate.queryForList(
                "SELECT LOWER(column_name) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = ?",
                String.class, tableName);
        return Set.copyOf(names);
    }
}