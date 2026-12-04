package com.lc.model.entity;

import com.lc.common.api.ErrorCode;
import com.lc.common.context.UserContext;
import com.lc.common.exception.BizException;
import com.lc.model.app.AppMapper;
import com.lc.model.app.AppRow;
import com.lc.model.module.ModuleMapper;
import com.lc.model.module.ModuleRow;
import com.lc.model.security.AdminGuard;
import com.lc.model.review.FieldReviewService;
import com.lc.model.review.FieldReviewRow;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** 实体与字段建模。 */
@Service
public class EntityService {

    private static final Pattern CODE_PATTERN = Pattern.compile("^[a-z][a-z0-9_]{1,40}$");
    /** 平台支持的字段类型，与 06 文档第 4 章一致。 */
    private static final Set<String> TYPES = Set.of(
            "STRING", "TEXT", "INT", "BIGINT", "DECIMAL", "BOOL", "DATE", "DATETIME", "DICT", "REF");
    private static final Set<String> PK_STRATEGIES = Set.of("AUTO", "SNOWFLAKE", "UUID");

    private final EntityMapper entityMapper;
    private final AppMapper appMapper;
    private final ModuleMapper moduleMapper;
    private final ReleaseMapper releaseMapper;
    private final FieldReviewService reviewService;
    private final AdminGuard adminGuard;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public EntityService(EntityMapper entityMapper, AppMapper appMapper, ModuleMapper moduleMapper,
                         ReleaseMapper releaseMapper, FieldReviewService reviewService, AdminGuard adminGuard) {
        this.entityMapper = entityMapper;
        this.appMapper = appMapper;
        this.moduleMapper = moduleMapper;
        this.releaseMapper = releaseMapper;
        this.reviewService = reviewService;
        this.adminGuard = adminGuard;
    }

    public List<EntityRow> list(Long appId, Long moduleId, String keyword) {
        adminGuard.requireAdmin();
        requireApp(appId);
        String kw = keyword == null || keyword.isBlank() ? null : keyword.trim();
        return entityMapper.list(UserContext.tenantId(), appId,
                moduleId == null ? 0L : moduleId, kw);
    }

    public EntityDetail detail(Long id) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        EntityRow row = entityMapper.findById(tenantId, id);
        if (row == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "实体不存在");
        }
        EntityDetail detail = new EntityDetail();
        detail.setId(row.id());
        detail.setAppId(row.appId());
        detail.setModuleId(row.moduleId());
        detail.setCode(row.code());
        detail.setName(row.name());
        detail.setTableName(row.tableName());
        detail.setPkStrategy(row.pkStrategy());
        detail.setRemark(row.remark());
        detail.setStatus(row.status());
        detail.setFields(entityMapper.listFields(id));
        detail.setLockedFields(new ArrayList<>(baseline(tenantId, id).keySet()));
        return detail;
    }

    @Transactional
    public Long create(EntityForm form) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        AppRow app = requireApp(form.appId());
        validateCode(form.code());
        checkModule(tenantId, form.appId(), form.moduleId());
        if (entityMapper.countByCode(tenantId, form.appId(), form.code(), null) > 0) {
            throw new BizException(ErrorCode.DATA_DUPLICATED, "同一应用下实体编码已存在：" + form.code());
        }
        String tableName = "biz_" + app.code() + "_" + form.code();
        if (entityMapper.countByTable(tenantId, tableName, null) > 0) {
            throw new BizException(ErrorCode.DATA_DUPLICATED, "物理表名已被占用：" + tableName);
        }
        EntityCommand cmd = new EntityCommand();
        cmd.setTenantId(tenantId);
        cmd.setAppId(form.appId());
        cmd.setModuleId(form.moduleId() == null ? 0L : form.moduleId());
        cmd.setCode(form.code());
        cmd.setName(form.name().trim());
        cmd.setTableName(tableName);
        cmd.setPkStrategy(normalizePk(form.pkStrategy()));
        cmd.setRemark(form.remark());
        cmd.setUserId(UserContext.require().userId());
        entityMapper.insert(cmd);
        saveFields(tenantId, cmd.getId(), form.fields());
        return cmd.getId();
    }

    @Transactional
    public void update(Long id, EntityForm form) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        EntityRow current = entityMapper.findById(tenantId, id);
        if (current == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "实体不存在");
        }
        checkModule(tenantId, current.appId(), form.moduleId());
        EntityCommand cmd = new EntityCommand();
        cmd.setTenantId(tenantId);
        cmd.setId(id);
        cmd.setModuleId(form.moduleId() == null ? 0L : form.moduleId());
        cmd.setName(form.name().trim());
        cmd.setPkStrategy(normalizePk(form.pkStrategy()));
        cmd.setRemark(form.remark());
        cmd.setUserId(UserContext.require().userId());
        guardPublishedFields(tenantId, id, form.fields());
        entityMapper.update(cmd);
        entityMapper.deleteFields(id);
        saveFields(tenantId, id, form.fields());
    }

    @Transactional
    public void updateStatus(Long id, Integer status) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        if (entityMapper.findById(tenantId, id) == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "实体不存在");
        }
        entityMapper.updateStatus(tenantId, id, status != null && status == 1 ? 1 : 0,
                UserContext.require().userId());
    }

    @Transactional
    public void delete(Long id) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        if (entityMapper.findById(tenantId, id) == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "实体不存在");
        }
        entityMapper.deleteFields(id);
        entityMapper.logicDelete(tenantId, id, UserContext.require().userId());
    }

    // ---------------- 内部 ----------------

    /**
     * 已发布字段锁定：字段一旦随发布落成物理列，改结构或删字段必须先进评审单，
     * 审批通过（APPROVED）且与本次提交的结构指纹一致时放行，并置为 APPLIED。
     */
    private void guardPublishedFields(Long tenantId, Long entityId, List<EntityForm.FieldForm> forms) {
        Map<String, String> base = baseline(tenantId, entityId);
        if (base.isEmpty()) {
            return;
        }
        Map<String, EntityForm.FieldForm> incoming = new LinkedHashMap<>();
        if (forms != null) {
            for (EntityForm.FieldForm f : forms) {
                if (f != null && f.code() != null) {
                    incoming.put(f.code(), f);
                }
            }
        }
        List<String> blocked = new ArrayList<>();
        List<Long> applied = new ArrayList<>();
        for (Map.Entry<String, String> e : base.entrySet()) {
            String code = e.getKey();
            EntityForm.FieldForm f = incoming.get(code);
            if (f == null) {
                Long reviewId = reviewService.matchApproved(tenantId, entityId, code, FieldReviewService.DROP, null);
                if (reviewId == null) {
                    blocked.add("删除字段 " + code);
                } else {
                    applied.add(reviewId);
                }
                continue;
            }
            String after = FieldReviewService.fingerprint(f.dataType(), f.length(), f.scale(),
                    f.required(), f.uniqueFlag(), f.defaultValue());
            if (after.equals(e.getValue())) {
                continue;
            }
            Long reviewId = reviewService.matchApproved(tenantId, entityId, code, FieldReviewService.MODIFY, after);
            if (reviewId == null) {
                blocked.add("修改字段结构 " + code);
            } else {
                applied.add(reviewId);
            }
        }
        if (!blocked.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST,
                    "以下字段已发布，修改或删除需先提交变更评审并通过审批：" + String.join("、", blocked));
        }
        reviewService.markApplied(applied);
    }

    /** 已发布字段基线：发布快照 + 已生效的变更单；老数据无快照时用当前字段全量兵底。 */
    private Map<String, String> baseline(Long tenantId, Long entityId) {
        Map<String, String> base = new LinkedHashMap<>();
        String snapshot = releaseMapper.latestSnapshot(tenantId, entityId);
        if (snapshot != null && !snapshot.isBlank()) {
            try {
                JsonNode root = objectMapper.readTree(snapshot);
                root.fieldNames().forEachRemaining(code -> base.put(code, root.get(code).asText()));
            } catch (Exception ignored) {
                // 快照损坏时回退到当前字段
                base.clear();
            }
        }
        if (base.isEmpty() && releaseMapper.maxVersion(tenantId, entityId) > 0) {
            for (FieldRow f : entityMapper.listFields(entityId)) {
                base.put(f.getCode(), FieldReviewService.fingerprint(f.getDataType(), f.getLength(),
                        f.getScale(), f.getRequired(), f.getUniqueFlag(), f.getDefaultValue()));
            }
        }
        // 已生效的变更单把基线推到新结构：MODIFY 用 after 覆盖，DROP 从基线移除
        for (FieldReviewRow r : reviewService.appliedList(tenantId, entityId)) {
            if (FieldReviewService.DROP.equals(r.changeType())) {
                base.remove(r.fieldCode());
            } else if (r.afterJson() != null && !r.afterJson().isBlank()) {
                base.put(r.fieldCode(), r.afterJson());
            }
        }
        return base;
    }

    private void saveFields(Long tenantId, Long entityId, List<EntityForm.FieldForm> forms) {
        if (forms == null || forms.isEmpty()) {
            return;
        }
        List<FieldRow> rows = new ArrayList<>();
        Set<String> codes = new HashSet<>();
        int sort = 0;
        for (EntityForm.FieldForm f : forms) {
            if (f.code() == null || !CODE_PATTERN.matcher(f.code()).matches()) {
                throw new BizException(ErrorCode.BAD_REQUEST,
                        "字段编码不合法：" + f.code() + "（小写字母开头，可含小写字母、数字、下划线）");
            }
            if (!codes.add(f.code())) {
                throw new BizException(ErrorCode.DATA_DUPLICATED, "字段编码重复：" + f.code());
            }
            String type = f.dataType() == null ? "" : f.dataType().toUpperCase();
            if (!TYPES.contains(type)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "字段类型不支持：" + f.dataType());
            }
            FieldRow row = new FieldRow();
            row.setTenantId(tenantId);
            row.setEntityId(entityId);
            row.setCode(f.code());
            row.setColumnName(f.code());
            row.setName(f.name() == null || f.name().isBlank() ? f.code() : f.name().trim());
            row.setDataType(type);
            row.setLength(f.length());
            row.setScale(f.scale());
            row.setRequired(f.required() != null && f.required() == 1 ? 1 : 0);
            row.setUniqueFlag(f.uniqueFlag() != null && f.uniqueFlag() == 1 ? 1 : 0);
            row.setDefaultValue(f.defaultValue());
            row.setDictCode(f.dictCode());
            row.setRefEntityId(f.refEntityId());
            row.setSort(f.sort() == null ? sort : f.sort());
            sort++;
            rows.add(row);
        }
        entityMapper.insertFields(rows);
    }

    private AppRow requireApp(Long appId) {
        AppRow app = appId == null ? null : appMapper.findById(UserContext.tenantId(), appId);
        if (app == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "应用不存在");
        }
        return app;
    }

    private void checkModule(Long tenantId, Long appId, Long moduleId) {
        if (moduleId == null || moduleId == 0) {
            return;
        }
        ModuleRow module = moduleMapper.findById(tenantId, moduleId);
        if (module == null || !appId.equals(module.appId())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "所属模块不存在或不属于当前应用");
        }
    }

    private static String normalizePk(String pk) {
        String value = pk == null || pk.isBlank() ? "AUTO" : pk.toUpperCase();
        if (!PK_STRATEGIES.contains(value)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "主键策略不支持：" + pk);
        }
        return value;
    }

    private void validateCode(String code) {
        if (code == null || !CODE_PATTERN.matcher(code).matches()) {
            throw new BizException(ErrorCode.BAD_REQUEST,
                    "实体编码只能以小写字母开头，包含小写字母、数字、下划线，长度 2~41");
        }
    }

    /** 前端提交的表单。 */
    public record EntityForm(Long appId, Long moduleId, String code, String name,
                             String pkStrategy, String remark, List<FieldForm> fields) {

        public record FieldForm(String code, String name, String dataType, Integer length, Integer scale,
                                Integer required, Integer uniqueFlag, String defaultValue,
                                String dictCode, Long refEntityId, Integer sort) {
        }
    }
}