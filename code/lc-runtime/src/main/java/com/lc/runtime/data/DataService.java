package com.lc.runtime.data;

import com.lc.common.api.ErrorCode;
import com.lc.common.api.PageResult;
import com.lc.common.context.UserContext;
import com.lc.common.exception.BizException;
import com.lc.runtime.dataperm.PermService;
import com.lc.runtime.meta.EntityMeta;
import com.lc.runtime.meta.FieldMeta;
import com.lc.runtime.meta.FormMeta;
import com.lc.runtime.meta.MetaMapper;
import com.lc.runtime.meta.ViewMeta;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

/** 按元数据驱动的业务数据读写：列名全部来自元数据白名单，值全部走占位符。 */
@Service
public class DataService {

    private static final Pattern COLUMN_PATTERN = Pattern.compile("^[a-z][a-z0-9_]{0,63}$");
    private static final Set<String> NUMERIC_TYPES = Set.of("INT", "BIGINT", "DECIMAL", "REF");
    private static final Set<String> DATE_TYPES = Set.of("DATE", "DATETIME");
    private static final Set<String> FILTER_OPS = Set.of(
            "eq", "ne", "like", "gt", "ge", "lt", "le", "in", "isnull", "notnull");
    private static final int MAX_FILTERS = 10;
    private static final int MAX_OR_GROUPS = 5;
    private static final int MAX_GROUP_FILTERS = 10;
    private static final int MAX_IN_VALUES = 50;

    private final MetaMapper metaMapper;
    private final JdbcTemplate jdbcTemplate;
    private final PermService permService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public DataService(MetaMapper metaMapper, JdbcTemplate jdbcTemplate, PermService permService) {
        this.metaMapper = metaMapper;
        this.jdbcTemplate = jdbcTemplate;
        this.permService = permService;
    }

    /** 运行时上下文：实体 + 字段白名单 + 表名 + 当前用户对该实体的数据权限。 */
    public record Ctx(EntityMeta entity, String table, List<FieldMeta> fields,
                      Map<String, FieldMeta> byCode, PermService.Perm perm) {
    }

    public Ctx context(Long entityId) {
        Long tenantId = UserContext.tenantId();
        EntityMeta entity = metaMapper.findEntityById(tenantId, entityId);
        if (entity == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "实体不存在");
        }
        if (entity.status() == null || entity.status() == 0) {
            throw new BizException(ErrorCode.BIZ_ERROR, "实体已停用");
        }
        String table = entity.tableName();
        if (table == null || !COLUMN_PATTERN.matcher(table).matches()) {
            throw new BizException(ErrorCode.BIZ_ERROR, "实体物理表名非法");
        }
        if (!tableExists(table)) {
            throw new BizException(ErrorCode.BIZ_ERROR, "业务表还没有创建，请先在实体设计里发布");
        }
        List<FieldMeta> fields = metaMapper.listFields(tenantId, entity.id());
        Map<String, FieldMeta> byCode = new LinkedHashMap<>();
        for (FieldMeta f : fields) {
            String col = columnOf(f);
            byCode.put(f.code(), f);
        }
        return new Ctx(entity, table, fields, byCode, permService.resolve(entity.id()));
    }

    public PageResult<Map<String, Object>> page(Long entityId, int page, int size, String keyword,
                                               String sortField, String sortOrder, Long viewId) {
        Ctx ctx = context(entityId);
        Long tenantId = UserContext.tenantId();
        int p = Math.max(page, 1);
        int s = Math.min(Math.max(size, 1), 200);
        int offset = (p - 1) * s;

        StringBuilder where = new StringBuilder(" WHERE tenant_id = ? AND deleted = 0");
        List<Object> args = new ArrayList<>();
        args.add(tenantId);
        appendRowScope(ctx, where, args);
        if (keyword != null && !keyword.isBlank()) {
            String kw = "%" + keyword.trim() + "%";
            List<String> conds = new ArrayList<>();
            for (FieldMeta f : ctx.fields()) {
                if ("STRING".equalsIgnoreCase(f.dataType()) || "TEXT".equalsIgnoreCase(f.dataType())
                        || "DICT".equalsIgnoreCase(f.dataType())) {
                    conds.add(columnOf(f) + " LIKE ?");
                    args.add(kw);
                }
            }
            if (!conds.isEmpty()) {
                where.append(" AND (").append(String.join(" OR ", conds)).append(")");
            }
        }
        applyViewFilters(ctx, tenantId, viewId, where, args);

        Integer total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + ctx.table() + where, Integer.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(s);
        pageArgs.add(offset);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + selectColumns(ctx) + " FROM " + ctx.table() + where
                        + " ORDER BY " + orderBy(ctx, sortField, sortOrder) + " LIMIT ? OFFSET ?", pageArgs.toArray());
        return PageResult.of(total == null ? 0L : total, p, s, rows);
    }

    /**
     * 视图筛选条件下推：视图配置里的 filters 在服务端拼成 WHERE，
     * 字段名走元数据白名单、操作符走枚举、值全部占位符，绝不拼接外部字符串。
     */
    private void applyViewFilters(Ctx ctx, Long tenantId, Long viewId, StringBuilder where, List<Object> args) {
        if (viewId == null) {
            return;
        }
        ViewMeta view = metaMapper.findViewById(tenantId, viewId);
        if (view == null || view.configJson() == null || view.configJson().isBlank()) {
            return;
        }
        // 视图必须属于当前实体，避免用 A 实体的视图筛选 B 实体的表
        if (view.entityId() == null || !view.entityId().equals(ctx.entity().id())) {
            return;
        }
        JsonNode filters;
        try {
            filters = objectMapper.readTree(view.configJson()).get("filters");
        } catch (Exception e) {
            return;
        }
        int applied = 0;
        if (filters != null && filters.isArray()) {
            for (JsonNode f : filters) {
                if (applied >= MAX_FILTERS) {
                    break;
                }
                if (!filterEnabled(f, ctx)) {
                    continue;
                }
                StringBuilder cond = new StringBuilder();
                if (!appendCondition(ctx, f, cond, args)) {
                    continue;
                }
                where.append(" AND ").append(cond);
                applied++;
            }
        }

        // 或条件组：组间 OR、组内 AND，整体作为一组括号条件与基础 filters 相与
        JsonNode orGroups;
        try {
            orGroups = objectMapper.readTree(view.configJson()).get("orGroups");
        } catch (Exception e) {
            return;
        }
        if (orGroups == null || !orGroups.isArray()) {
            return;
        }
        List<String> groupSql = new ArrayList<>();
        for (JsonNode group : orGroups) {
            if (groupSql.size() >= MAX_OR_GROUPS) {
                break;
            }
            if (group == null || !group.isArray() || group.isEmpty()) {
                continue;
            }
            List<String> parts = new ArrayList<>();
            for (JsonNode f : group) {
                if (parts.size() >= MAX_GROUP_FILTERS) {
                    break;
                }
                if (!filterEnabled(f, ctx)) {
                    continue;
                }
                StringBuilder cond = new StringBuilder();
                if (appendCondition(ctx, f, cond, args)) {
                    parts.add(cond.toString());
                }
            }
            if (!parts.isEmpty()) {
                groupSql.add("(" + String.join(" AND ", parts) + ")");
            }
        }
        if (!groupSql.isEmpty()) {
            where.append(" AND (").append(String.join(" OR ", groupSql)).append(")");
        }
    }

    /** 条件可整体关闭（enabled=false），用于设计器临时停用而不删除。 */
    private boolean filterEnabled(JsonNode f, Ctx ctx) {
        return f != null && f.isObject() && f.path("enabled").asBoolean(true);
    }

    /**
     * 单条条件拼成 SQL 片段（不带 AND 前缀）。返回 false 表示该条件不成立、应跳过。
     * 字段名走元数据白名单，操作符走枚举，值全部占位符。
     */
    private boolean appendCondition(Ctx ctx, JsonNode f, StringBuilder out, List<Object> args) {
        String field = f.path("field").asText("").trim();
        String op = f.path("op").asText("eq").trim().toLowerCase();
        if (field.isEmpty() || !FILTER_OPS.contains(op)) {
            return false;
        }
        String column;
        FieldMeta meta = null;
        if ("id".equalsIgnoreCase(field)) {
            column = "id";
        } else {
            meta = ctx.byCode().get(field);
            if (meta == null) {
                return false;
            }
            column = columnOf(meta);
            if (!COLUMN_PATTERN.matcher(column).matches()) {
                return false;
            }
        }
        String raw = resolveContextValue(f.path("value").asText(""));
        switch (op) {
            case "isnull" -> out.append(column).append(" IS NULL");
            case "notnull" -> out.append(column).append(" IS NOT NULL");
            case "in" -> {
                List<String> parts = new ArrayList<>();
                for (String s : raw.split(",")) {
                    String v = s.trim();
                    if (!v.isEmpty() && parts.size() < MAX_IN_VALUES) {
                        parts.add(v);
                    }
                }
                if (parts.isEmpty()) {
                    return false;
                }
                out.append(column).append(" IN (")
                        .append(String.join(", ", parts.stream().map(p -> "?").toList())).append(")");
                for (String p : parts) {
                    args.add(coerceFilterValue(meta, p));
                }
            }
            default -> {
                if (raw.isBlank()) {
                    return false;
                }
                String sqlOp = switch (op) {
                    case "ne" -> "<>";
                    case "like" -> "LIKE";
                    case "gt" -> ">";
                    case "ge" -> ">=";
                    case "lt" -> "<";
                    case "le" -> "<=";
                    default -> "=";
                };
                out.append(column).append(" ").append(sqlOp).append(" ?");
                args.add("like".equals(op) ? "%" + raw.trim() + "%" : coerceFilterValue(meta, raw));
            }
        }
        return true;
    }

    /** 筛选值中的 ${var} 上下文变量：只支持白名单，未知变量原样返回（后端校验已拦住）。 */
    private String resolveContextValue(String raw) {
        if (raw == null) {
            return "";
        }
        String value = raw.trim();
        if (value.length() <= 3 || !value.startsWith("${") || !value.endsWith("}")) {
            return raw;
        }
        String var = value.substring(2, value.length() - 1).trim();
        return switch (var) {
            case "currentUserId" -> String.valueOf(UserContext.userId());
            case "currentUsername" -> {
                String name = UserContext.require().username();
                yield name == null ? "" : name;
            }
            case "currentDeptId" -> {
                Long deptId = UserContext.require().deptId();
                yield deptId == null ? "" : String.valueOf(deptId);
            }
            case "today" -> java.time.LocalDate.now().toString();
            default -> raw;
        };
    }

    /** 筛选值按字段类型转换；转换失败时按字符串比较（不阻断查询）。 */
    private Object coerceFilterValue(FieldMeta meta, String raw) {
        String value = raw == null ? "" : raw.trim();
        if (meta == null) {
            try {
                return Long.valueOf(value);
            } catch (NumberFormatException e) {
                return value;
            }
        }
        String type = meta.dataType() == null ? "STRING" : meta.dataType().toUpperCase();
        try {
            switch (type) {
                case "INT":
                case "BIGINT":
                case "REF":
                    return Long.valueOf(value);
                case "DECIMAL":
                    return new BigDecimal(value);
                case "BOOL": {
                    String v = value.toLowerCase();
                    return ("1".equals(v) || "true".equals(v) || "是".equals(v)) ? 1 : 0;
                }
                default:
                    return value;
            }
        } catch (RuntimeException e) {
            return value;
        }
    }

    /**
     * 排序子句：只允许 id 或实体已定义字段，方向只允许 asc/desc，
     * 非法值直接忽略回落 id DESC，绝不把外部字符串拼进 SQL。
     */
    private String orderBy(Ctx ctx, String sortField, String sortOrder) {
        String field = sortField == null ? "" : sortField.trim();
        String dir = "desc".equalsIgnoreCase(sortOrder == null ? "" : sortOrder.trim()) ? "DESC" : "ASC";
        if (field.isEmpty()) {
            return "id DESC";
        }
        if ("id".equalsIgnoreCase(field)) {
            return "id " + dir;
        }
        FieldMeta meta = ctx.byCode().get(field.toLowerCase());
        if (meta == null) {
            return "id DESC";
        }
        String column = columnOf(meta);
        if (!COLUMN_PATTERN.matcher(column).matches()) {
            return "id DESC";
        }
        return column + " " + dir;
    }

    public Map<String, Object> detail(Long entityId, Long id) {
        Ctx ctx = context(entityId);
        Long tenantId = UserContext.tenantId();
        StringBuilder where = new StringBuilder(" WHERE id = ? AND tenant_id = ? AND deleted = 0");
        List<Object> args = new ArrayList<>();
        args.add(id);
        args.add(tenantId);
        appendRowScope(ctx, where, args);
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                "SELECT " + selectColumns(ctx) + " FROM " + ctx.table() + where, args.toArray());
        if (rows.isEmpty()) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "数据不存在");
        }
        return rows.get(0);
    }

    /**
     * 行级数据范围：SELF 只能看/改本人创建的数据；DEPT / DEPT_SUB 按 dept_id 限本部门（及下级）。
     * 条件拼在 tenant_id 之后，参数继续追加到同一个 args 列表。
     */
    private void appendRowScope(Ctx ctx, StringBuilder where, List<Object> args) {
        appendRowScope(ctx, ctx.perm(), where, args);
    }

    private void appendRowScope(Ctx ctx, PermService.Perm perm, StringBuilder where, List<Object> args) {
        if (perm == null || "ALL".equals(perm.rowScope())) {
            return;
        }
        if (perm.selfOnly()) {
            where.append(" AND created_by = ?");
            args.add(UserContext.userId());
            return;
        }
        if (!ctx.byCode().containsKey("dept_id")) {
            // 配了部门范围但业务表没有 dept_id 列：宁可不让看，也不能越权全放
            where.append(" AND 1 = 0");
            return;
        }
        List<Long> deptIds = perm.deptIds();
        if (deptIds == null || deptIds.isEmpty()) {
            where.append(" AND 1 = 0");
            return;
        }
        where.append(" AND dept_id IN (").append(String.join(",", Collections.nCopies(deptIds.size(), "?"))).append(")");
        args.addAll(deptIds);
    }

    @Transactional
    public Long create(Long entityId, Map<String, Object> body) {
        Ctx ctx = context(entityId);
        Long tenantId = UserContext.tenantId();
        Long userId = UserContext.require().userId();
        validate(ctx, body, null, true);
        requireWritableRequired(ctx);

        List<String> cols = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        Object generatedId = generatedId(ctx);
        if (generatedId != null) {
            cols.add("id");
            args.add(generatedId);
        }
        for (FieldMeta f : ctx.fields()) {
            if (!ctx.perm().canWrite(f.code())) {
                continue;
            }
            Object value = coerce(f, body.get(f.code()));
            if (value == null && f.defaultValue() != null && !f.defaultValue().isBlank()) {
                value = coerce(f, f.defaultValue());
            }
            if (value != null) {
                cols.add(columnOf(f));
                args.add(value);
            }
        }
        cols.add("tenant_id");
        args.add(tenantId);
        cols.add("created_by");
        args.add(userId);
        cols.add("updated_by");
        args.add(userId);
        // 有 dept_id 列时自动归属到当前用户部门，作为 DEPT / DEPT_SUB 行范围的依据
        if (ctx.byCode().containsKey("dept_id") && !cols.contains("dept_id")) {
            Long deptId = UserContext.require().deptId();
            if (deptId != null && deptId > 0) {
                cols.add("dept_id");
                args.add(deptId);
            }
        }

        String placeholders = String.join(", ", cols.stream().map(c -> "?").toList());
        String sql = "INSERT INTO " + ctx.table() + " (" + String.join(", ", cols) + ") VALUES (" + placeholders + ")";
        jdbcTemplate.update(sql, args.toArray());
        if (generatedId != null) {
            return ((Number) generatedId).longValue();
        }
        Long newId = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        return newId == null ? 0L : newId;
    }

    @Transactional
    public void update(Long entityId, Long id, Map<String, Object> body) {
        Ctx ctx = context(entityId);
        Long tenantId = UserContext.tenantId();
        Long userId = UserContext.require().userId();
        detail(entityId, id);
        validate(ctx, body, id, false);

        List<String> sets = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        for (FieldMeta f : ctx.fields()) {
            if (!ctx.perm().canWrite(f.code())) {
                continue;
            }
            if (!body.containsKey(f.code())) {
                continue;
            }
            sets.add(columnOf(f) + " = ?");
            args.add(coerce(f, body.get(f.code())));
        }
        if (sets.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "没有可更新的字段");
        }
        sets.add("updated_by = ?");
        args.add(userId);
        sets.add("updated_at = NOW()");
        args.add(id);
        args.add(tenantId);
        jdbcTemplate.update("UPDATE " + ctx.table() + " SET " + String.join(", ", sets)
                + " WHERE id = ? AND tenant_id = ? AND deleted = 0", args.toArray());
    }

    @Transactional
    public void delete(Long entityId, Long id) {
        Ctx ctx = context(entityId);
        Long tenantId = UserContext.tenantId();
        Long userId = UserContext.require().userId();
        detail(entityId, id);
        jdbcTemplate.update("UPDATE " + ctx.table() + " SET deleted = 1, updated_by = ?, updated_at = NOW()"
                + " WHERE id = ? AND tenant_id = ?", userId, id, tenantId);
        cascadeDeleteChildren(ctx, id);
    }

    /**
     * 删除主表行时，按该实体表单里的 subtable 配置逻辑删除明细行。
     * 只做一层（主 → 子）；子表若自身还挂孙表，需单独处理。
     */
    private void cascadeDeleteChildren(Ctx parent, Long parentId) {
        Long tenantId = UserContext.tenantId();
        Long userId = UserContext.require().userId();
        List<FormMeta> forms = metaMapper.listFormsByEntity(tenantId, parent.entity().id());
        Set<String> handled = new HashSet<>();
        for (FormMeta form : forms) {
            if (form.schemaJson() == null || form.schemaJson().isBlank()) {
                continue;
            }
            JsonNode schema;
            try {
                schema = objectMapper.readTree(form.schemaJson());
            } catch (Exception e) {
                continue;
            }
            List<JsonNode> subs = new ArrayList<>();
            collectSubtables(schema, subs);
            for (JsonNode node : subs) {
                JsonNode props = node.get("props");
                if (props == null || !props.isObject()) {
                    continue;
                }
                long childEntityId = props.path("entityId").asLong(0);
                String foreignKey = props.path("foreignKey").asText("");
                if (childEntityId <= 0 || foreignKey.isBlank()) {
                    continue;
                }
                if (!handled.add(childEntityId + ":" + foreignKey)) {
                    continue;
                }
                EntityMeta child = metaMapper.findEntityById(tenantId, childEntityId);
                if (child == null || child.tableName() == null || child.tableName().isBlank()) {
                    continue;
                }
                String column = null;
                for (FieldMeta f : metaMapper.listFields(tenantId, childEntityId)) {
                    if (f.code().equals(foreignKey)) {
                        column = f.columnName();
                        break;
                    }
                }
                if (column == null || !COLUMN_PATTERN.matcher(column).matches()) {
                    continue;
                }
                if (!tableExists(child.tableName())) {
                    continue;
                }
                jdbcTemplate.update("UPDATE " + child.tableName() + " SET deleted = 1, updated_by = ?, updated_at = NOW()"
                        + " WHERE " + column + " = ? AND tenant_id = ? AND deleted = 0", userId, parentId, tenantId);
            }
        }
    }

    /** 递归收集表单结构里的 subtable 节点（顶层 children 与分组嵌套都覆盖）。 */
    private void collectSubtables(JsonNode node, List<JsonNode> out) {
        if (node == null || node.isNull()) {
            return;
        }
        if (node.isArray()) {
            for (JsonNode item : node) {
                collectSubtables(item, out);
            }
            return;
        }
        if (!node.isObject()) {
            return;
        }
        if ("subtable".equals(node.path("type").asText(""))) {
            out.add(node);
        }
        collectSubtables(node.get("children"), out);
    }

    /** 校验：必填、字典取值、唯一。full=false 表示部分更新，未提交的字段不要求必填。 */
    private void validate(Ctx ctx, Map<String, Object> body, Long excludeId, boolean full) {
        Long tenantId = UserContext.tenantId();
        List<String> errors = new ArrayList<>();
        for (FieldMeta f : ctx.fields()) {
            if (!ctx.perm().canWrite(f.code())) {
                continue;
            }
            Object raw = body.get(f.code());
            if (!full && !body.containsKey(f.code())) {
                continue;
            }
            boolean required = f.required() != null && f.required() == 1;
            boolean blank = raw == null || (raw instanceof String s && s.isBlank());
            if (required && blank && f.defaultValue() == null) {
                errors.add(f.name() + "不能为空");
                continue;
            }
            if (blank) {
                continue;
            }
            if ("DICT".equalsIgnoreCase(f.dataType()) && f.dictCode() != null && !f.dictCode().isBlank()) {
                Integer typeExists = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM lc_dict_type WHERE tenant_id = ? AND code = ? AND status = 1",
                        Integer.class, tenantId, f.dictCode());
                // 字典类型未维护时不阻断写入，避免元数据先行、字典后补时整张表写不进去
                if (typeExists != null && typeExists > 0) {
                    Integer hit = jdbcTemplate.queryForObject(
                            "SELECT COUNT(*) FROM lc_dict_item WHERE tenant_id = ? AND type_code = ? AND value = ? AND status = 1",
                            Integer.class, tenantId, f.dictCode(), String.valueOf(raw));
                    if (hit == null || hit == 0) {
                        errors.add(f.name() + "的取值 " + raw + " 不在字典 " + f.dictCode() + " 中");
                    }
                }
            }
            if (f.uniqueFlag() != null && f.uniqueFlag() == 1) {
                String sql = "SELECT COUNT(*) FROM " + ctx.table() + " WHERE tenant_id = ? AND deleted = 0 AND "
                        + columnOf(f) + " = ?" + (excludeId == null ? "" : " AND id != ?");
                Integer hit = excludeId == null
                        ? jdbcTemplate.queryForObject(sql, Integer.class, tenantId, raw)
                        : jdbcTemplate.queryForObject(sql, Integer.class, tenantId, raw, excludeId);
                if (hit != null && hit > 0) {
                    errors.add(f.name() + "已存在");
                }
            }
        }
        if (!errors.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, String.join("；", errors));
        }
    }

    /** 按字段类型转换前端提交的值。 */
    private Object coerce(FieldMeta f, Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value);
        if (text.isBlank()) {
            return null;
        }
        String type = f.dataType() == null ? "STRING" : f.dataType().toUpperCase();
        try {
            switch (type) {
                case "INT":
                case "BIGINT":
                case "REF":
                    return Long.valueOf(text.trim());
                case "DECIMAL":
                    return new BigDecimal(text.trim());
                case "BOOL": {
                    String v = text.trim().toLowerCase();
                    return ("1".equals(v) || "true".equals(v) || "是".equals(v)) ? 1 : 0;
                }
                case "DATE":
                case "DATETIME":
                    return text.trim();
                default:
                    return text;
            }
        } catch (NumberFormatException e) {
            throw new BizException(ErrorCode.BAD_REQUEST, f.name() + "的格式不正确");
        }
    }

    /** 雪花/UUID 主键由应用生成；AUTO 交给数据库自增。 */
    private Object generatedId(Ctx ctx) {
        String strategy = ctx.entity().pkStrategy() == null ? "AUTO" : ctx.entity().pkStrategy().toUpperCase();
        switch (strategy) {
            case "UUID":
                return UUID.randomUUID().toString();
            case "SNOWFLAKE":
                return snowflakeId();
            default:
                return null;
        }
    }

    private static final AtomicLong SEQ = new AtomicLong();

    /**
     * 运行时主键：秒级时间戳（自 2025-01-01）+ 20 位序号，结果约 14 位，
     * 落在 JS Number 的安全整数范围内（< 2^53），前端不会因精度丢失而找不到记录。
     */
    private long snowflakeId() {
        long seconds = System.currentTimeMillis() / 1000 - 1735689600L;
        return seconds * 1_000_000L + (SEQ.getAndIncrement() & 0xFFFFFL);
    }

    /** 子表行列表：父行可见才看得到子行，行范围沿用父实体（主表规则下推）。 */
    public List<Map<String, Object>> subList(Long parentEntityId, Long parentId,
                                             Long childEntityId, String foreignKey) {
        Ctx parent = context(parentEntityId);
        detail(parentEntityId, parentId);
        Ctx child = context(childEntityId);
        FieldMeta fk = requireForeign(child, foreignKey);
        StringBuilder where = new StringBuilder(" WHERE tenant_id = ? AND deleted = 0 AND " + columnOf(fk) + " = ?");
        List<Object> args = new ArrayList<>();
        args.add(UserContext.tenantId());
        args.add(parentId);
        appendRowScope(child, parent.perm(), where, args);
        return jdbcTemplate.queryForList(
                "SELECT " + selectColumns(child) + " FROM " + child.table() + where
                        + " ORDER BY id ASC LIMIT 200", args.toArray());
    }

    /** 新增子表行：外键一律用路径里的父行 id 覆盖，前端传的会被丢弃。 */
    @Transactional
    public Long subCreate(Long parentEntityId, Long parentId, Long childEntityId,
                          String foreignKey, Map<String, Object> values) {
        detail(parentEntityId, parentId);
        Ctx child = context(childEntityId);
        requireForeign(child, foreignKey);
        Map<String, Object> body = new LinkedHashMap<>();
        if (values != null) {
            body.putAll(values);
        }
        body.put(foreignKey, parentId);
        return create(childEntityId, body);
    }

    /** 修改子表行：先验归属，外键字段不允许改。 */
    @Transactional
    public void subUpdate(Long parentEntityId, Long parentId, Long childEntityId,
                          String foreignKey, Long childId, Map<String, Object> values) {
        detail(parentEntityId, parentId);
        Ctx child = context(childEntityId);
        requireForeign(child, foreignKey);
        requireChildRow(child, childId, parentId, foreignKey);
        Map<String, Object> body = new LinkedHashMap<>();
        if (values != null) {
            body.putAll(values);
        }
        body.remove(foreignKey);
        body.remove("id");
        if (body.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "没有可更新的字段");
        }
        update(childEntityId, childId, body);
    }

    /** 删除子表行：同样先验归属，避免跳父行删别人的明细。 */
    @Transactional
    public void subDelete(Long parentEntityId, Long parentId, Long childEntityId,
                          String foreignKey, Long childId) {
        detail(parentEntityId, parentId);
        Ctx child = context(childEntityId);
        requireForeign(child, foreignKey);
        requireChildRow(child, childId, parentId, foreignKey);
        delete(childEntityId, childId);
    }

    /** 外键字段必须是子实体字段，且类型能装得下主表 id。 */
    private FieldMeta requireForeign(Ctx child, String foreignKey) {
        if (foreignKey == null || foreignKey.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "未指定外键字段");
        }
        FieldMeta fk = child.byCode().get(foreignKey);
        if (fk == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "外键字段 " + foreignKey + " 不在子实体中");
        }
        String type = fk.dataType() == null ? "" : fk.dataType().toUpperCase();
        if (!NUMERIC_TYPES.contains(type) && !"STRING".equals(type) && !"TEXT".equals(type)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "外键字段类型不支持：" + type);
        }
        return fk;
    }

    private void requireChildRow(Ctx child, Long childId, Long parentId, String foreignKey) {
        FieldMeta fk = requireForeign(child, foreignKey);
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + child.table() + " WHERE id = ? AND tenant_id = ?"
                        + " AND deleted = 0 AND " + columnOf(fk) + " = ?",
                Integer.class, childId, UserContext.tenantId(), parentId);
        if (count == null || count == 0) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "子表数据不存在");
        }
    }

    /** 必填字段不可写时新增必然失败（物理列是 NOT NULL），提前给出可读的错误。 */
    private void requireWritableRequired(Ctx ctx) {
        List<String> bad = new ArrayList<>();
        for (FieldMeta f : ctx.fields()) {
            if (!ctx.perm().canWrite(f.code()) && f.required() != null && f.required() == 1) {
                bad.add(f.code());
            }
        }
        if (!bad.isEmpty()) {
            throw new BizException(ErrorCode.FORBIDDEN, "必填字段不可写，无法新增数据：" + String.join(",", bad));
        }
    }

    private String selectColumns(Ctx ctx) {
        StringBuilder sb = new StringBuilder("id");
        for (FieldMeta f : ctx.fields()) {
            if (!ctx.perm().canRead(f.code())) {
                continue;
            }
            sb.append(", ").append(columnOf(f)).append(" AS ").append(f.code().toLowerCase());
        }
        return sb.toString();
    }

    private String columnOf(FieldMeta f) {
        String col = f.columnName() == null || f.columnName().isBlank() ? f.code() : f.columnName();
        if (!COLUMN_PATTERN.matcher(col).matches()) {
            throw new BizException(ErrorCode.BIZ_ERROR, "字段列名非法：" + col);
        }
        return col;
    }

    private boolean tableExists(String table) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = ?",
                Integer.class, table);
        return count != null && count > 0;
    }
}