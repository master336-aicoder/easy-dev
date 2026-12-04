package com.lc.model.form;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lc.common.api.ErrorCode;
import com.lc.common.context.UserContext;
import com.lc.common.exception.BizException;
import com.lc.model.entity.EntityMapper;
import com.lc.model.entity.EntityRow;
import com.lc.model.entity.FieldRow;
import com.lc.model.security.AdminGuard;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** 表单设计：FormSchema 的增删改查与元数据一致性校验。 */
@Service
public class FormService {

    private static final Pattern CODE_PATTERN = Pattern.compile("^[a-z][a-z0-9_]{1,40}$");
    private static final Set<String> MODES = Set.of("CREATE", "EDIT", "VIEW");
    /** 联动规则约束：动作枚举、比较符枚举、条数上限。 */
    public static final Set<String> RULE_ACTIONS = Set.of("SHOW", "HIDE", "ENABLE", "DISABLE", "REQUIRED", "OPTIONAL");
    public static final Set<String> RULE_OPS = Set.of("eq", "ne", "in", "notnull", "isnull");
    public static final int MAX_RULES = 30;
    public static final int MAX_WHEN = 5;
    public static final int MAX_SUBTABLE_COLUMNS = 20;
    /** 子表列可选的控件类型；不填按 input 处理，保持旧配置兼容。 */
    public static final Set<String> SUBTABLE_CONTROLS = Set.of("input", "textarea", "number", "select", "date", "switch");

    private final FormMapper formMapper;
    private final EntityMapper entityMapper;
    private final AdminGuard adminGuard;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public FormService(FormMapper formMapper, EntityMapper entityMapper, AdminGuard adminGuard) {
        this.formMapper = formMapper;
        this.entityMapper = entityMapper;
        this.adminGuard = adminGuard;
    }

    /** 表单详情：行信息 + schema。 */
    public record FormDetail(FormRow form, String schemaJson) {
    }

    public record FormForm(String code, String name, String mode, String schemaJson) {
    }

    public List<FormRow> list(Long entityId, String keyword) {
        Long tenantId = UserContext.tenantId();
        requireEntity(tenantId, entityId);
        return formMapper.list(tenantId, entityId, keyword == null ? null : keyword.trim());
    }

    public FormDetail detail(Long id) {
        Long tenantId = UserContext.tenantId();
        FormRow row = formMapper.findById(tenantId, id);
        if (row == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "表单不存在");
        }
        return new FormDetail(row, formMapper.findSchema(tenantId, id));
    }

    /** 渲染取 schema：停用表单不可用。 */
    public String schema(Long id) {
        Long tenantId = UserContext.tenantId();
        FormRow row = formMapper.findById(tenantId, id);
        if (row == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "表单不存在");
        }
        if (row.status() != null && row.status() == 0) {
            throw new BizException(ErrorCode.BIZ_ERROR, "表单已停用");
        }
        String json = formMapper.findSchema(tenantId, id);
        return json == null ? "" : json;
    }

    @Transactional
    public Long create(Long entityId, FormForm form) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        Long userId = UserContext.require().userId();
        EntityRow entity = requireEntity(tenantId, entityId);

        String code = normalizeCode(form.code());
        String mode = normalizeMode(form.mode());
        if (formMapper.countByCode(tenantId, entityId, code) > 0) {
            throw new BizException(ErrorCode.DATA_DUPLICATED, "表单编码重复：" + code);
        }

        String schema = form.schemaJson();
        if (schema == null || schema.isBlank()) {
            schema = buildDefaultSchema(entity, entityMapper.listFields(entityId));
        } else {
            validateSchema(entityId, schema);
            schema = enrichDicts(entityId, schema);
        }

        FormCommand cmd = new FormCommand();
        cmd.setTenantId(tenantId);
        cmd.setAppId(entity.appId());
        cmd.setEntityId(entityId);
        cmd.setCode(code);
        cmd.setName(requireName(form.name()));
        cmd.setMode(mode);
        cmd.setSchemaJson(schema);
        cmd.setStatus(1);
        cmd.setCreatedBy(userId);
        cmd.setUpdatedBy(userId);
        formMapper.insert(cmd);
        return cmd.getId();
    }

    @Transactional
    public void update(Long id, FormForm form) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        Long userId = UserContext.require().userId();
        FormRow row = formMapper.findById(tenantId, id);
        if (row == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "表单不存在");
        }
        String schema = form.schemaJson();
        if (schema != null && !schema.isBlank()) {
            validateSchema(row.entityId(), schema);
            schema = enrichDicts(row.entityId(), schema);
        }
        FormCommand cmd = new FormCommand();
        cmd.setTenantId(tenantId);
        cmd.setId(id);
        cmd.setName(requireName(form.name()));
        cmd.setMode(normalizeMode(form.mode()));
        cmd.setSchemaJson(schema == null || schema.isBlank() ? formMapper.findSchema(tenantId, id) : schema);
        cmd.setUpdatedBy(userId);
        formMapper.update(cmd);
    }

    public void updateStatus(Long id, Integer status) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        Long userId = UserContext.require().userId();
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "状态只能是 0 或 1");
        }
        if (formMapper.findById(tenantId, id) == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "表单不存在");
        }
        formMapper.updateStatus(tenantId, id, status, userId);
    }

    public void delete(Long id) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        Long userId = UserContext.require().userId();
        if (formMapper.findById(tenantId, id) == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "表单不存在");
        }
        formMapper.logicDelete(tenantId, id, userId);
    }

    /**
     * 保存前把字典字段的 dictCode 回填到 schema：前端手写的 JSON 常常只写了组件类型，
     * 没写 dictCode，渲染时下拉就会是空的。
     */
    public String enrichDicts(Long entityId, String schemaJson) {
        try {
            JsonNode root = objectMapper.readTree(schemaJson);
            Map<String, String> dictOf = new HashMap<>();
            for (FieldRow f : entityMapper.listFields(entityId)) {
                if (f.getDictCode() != null && !f.getDictCode().isBlank()) {
                    dictOf.put(f.getCode(), f.getDictCode());
                }
            }
            if (dictOf.isEmpty()) {
                return schemaJson;
            }
            boolean[] changed = {false};
            fillDicts(root, dictOf, changed);
            return changed[0] ? objectMapper.writeValueAsString(root) : schemaJson;
        } catch (Exception e) {
            return schemaJson;
        }
    }

    private void fillDicts(JsonNode node, Map<String, String> dictOf, boolean[] changed) {
        if (node == null) {
            return;
        }
        if (node.isObject()) {
            JsonNode field = node.get("field");
            JsonNode type = node.get("type");
            if (field != null && type != null && "select".equals(type.asText())) {
                String dictCode = dictOf.get(field.asText());
                if (dictCode != null) {
                    ObjectNode obj = (ObjectNode) node;
                    JsonNode propsNode = node.get("props");
                    ObjectNode props = propsNode != null && propsNode.isObject()
                            ? (ObjectNode) propsNode
                            : obj.putObject("props");
                    JsonNode exists = props.get("dictCode");
                    if (exists == null || exists.asText().isBlank()) {
                        props.put("dictCode", dictCode);
                        changed[0] = true;
                    }
                }
            }
            node.fields().forEachRemaining(e -> fillDicts(e.getValue(), dictOf, changed));
        } else if (node.isArray()) {
            for (JsonNode child : node) {
                fillDicts(child, dictOf, changed);
            }
        }
    }

    /** 按实体字段生成默认 schema：每个字段一行两列，类型映射到组件。 */
    public String buildDefaultSchema(EntityRow entity, List<FieldRow> fields) {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("schemaVersion", "1.0");
        root.put("formId", 0);
        root.put("code", entity.code());
        root.put("entityId", entity.id());
        ObjectNode layout = root.putObject("layout");
        layout.put("type", "grid");
        layout.put("gutter", 16);
        layout.put("labelWidth", 120);
        layout.put("labelPosition", "right");

        ArrayNode children = root.putArray("children");
        ObjectNode group = objectMapper.createObjectNode();
        group.put("type", "group");
        group.put("title", "基本信息");
        group.put("collapsed", false);
        ArrayNode groupChildren = group.putArray("children");

        for (FieldRow f : fields) {
            ObjectNode node = objectMapper.createObjectNode();
            node.put("type", componentOf(f.getDataType()));
            node.put("field", f.getCode());
            node.put("label", f.getName());
            node.put("span", 12);
            ObjectNode props = node.putObject("props");
            props.put("placeholder", "请输入" + f.getName());
            if (f.getLength() != null && f.getLength() > 0) {
                props.put("maxlength", f.getLength());
            }
            if (f.getDictCode() != null && !f.getDictCode().isBlank()) {
                props.put("dictCode", f.getDictCode());
            }
            ArrayNode validate = node.putArray("validate");
            ObjectNode rule = objectMapper.createObjectNode();
            rule.put("required", f.getRequired() != null && f.getRequired() == 1);
            rule.put("message", f.getName() + (f.getRequired() != null && f.getRequired() == 1 ? "不能为空" : "格式不正确"));
            validate.add(rule);
            groupChildren.add(node);
        }
        children.add(group);
        root.putArray("rules");
        return root.toString();
    }

    /** 校验 schema 与实体字段一致：字段必须存在、span 1~24、节点类型非空。 */
    public void validateSchema(Long entityId, String schemaJson) {
        JsonNode root;
        try {
            root = objectMapper.readTree(schemaJson);
        } catch (Exception e) {
            throw new BizException(ErrorCode.BAD_REQUEST, "表单 JSON 格式错误");
        }
        if (root == null || !root.isObject()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "表单结构必须是 JSON 对象");
        }
        List<FieldRow> fields = entityMapper.listFields(entityId);
        Map<String, FieldRow> byCode = new HashMap<>();
        for (FieldRow f : fields) {
            byCode.put(f.getCode(), f);
        }
        List<String> errors = new ArrayList<>();
        JsonNode children = root.get("children");
        if (children == null || !children.isArray()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "表单缺少 children 数组");
        }
        walk(children, byCode, errors, entityId);
        validateRules(root.get("rules"), byCode, errors);
        if (!errors.isEmpty()) {
            String msg = errors.stream().limit(5).collect(Collectors.joining("；"));
            throw new BizException(ErrorCode.BAD_REQUEST, "表单配置校验失败：" + msg
                    + (errors.size() > 5 ? " 等 " + errors.size() + " 处" : ""));
        }
    }

    private void walk(JsonNode nodes, Map<String, FieldRow> byCode, List<String> errors, Long entityId) {
        for (JsonNode node : nodes) {
            String type = node.path("type").asText("");
            if (type.isBlank()) {
                errors.add("存在缺少 type 的节点");
            }
            if ("subtable".equals(type)) {
                validateSubtable(node, errors, entityId);
                continue;
            }
            String field = node.path("field").asText("");
            if (!field.isBlank()) {
                FieldRow f = byCode.get(field);
                if (f == null) {
                    errors.add("字段 " + field + " 不在实体中");
                } else {
                    String expected = componentOf(f.getDataType());
                    if (!type.equals(expected) && !"subtable".equals(type)) {
                        errors.add("字段 " + field + " 组件类型应为 " + expected + "，实际 " + type);
                    }
                }
            }
            if (node.has("span")) {
                int span = node.path("span").asInt(0);
                if (span < 1 || span > 24) {
                    errors.add("字段 " + (field.isBlank() ? type : field) + " 的 span 必须在 1~24");
                }
            }
            JsonNode sub = node.get("children");
            if (sub != null && sub.isArray()) {
                walk(sub, byCode, errors, entityId);
            }
        }
    }

    /**
     * 子表节点：props.entityId 指向子实体，foreignKey 是子实体里指向主表的外键字段，columns 是展示列。
     * 子表节点没有对应的主表字段，因此不走字段归属校验，改为校验子实体与子字段。
     */
    private void validateSubtable(JsonNode node, List<String> errors, Long entityId) {
        String label = node.path("label").asText("子表");
        JsonNode props = node.get("props");
        if (props == null || !props.isObject()) {
            errors.add("子表「" + label + "」缺少 props 配置");
            return;
        }
        long childEntityId = props.path("entityId").asLong(0);
        if (childEntityId <= 0) {
            errors.add("子表「" + label + "」未指定子实体");
            return;
        }
        if (entityId != null && childEntityId == entityId) {
            errors.add("子表「" + label + "」不能指向主实体自身");
            return;
        }
        EntityRow child = entityMapper.findById(UserContext.tenantId(), childEntityId);
        if (child == null) {
            errors.add("子表「" + label + "」的子实体不存在");
            return;
        }
        List<FieldRow> childFields = entityMapper.listFields(childEntityId);
        Map<String, FieldRow> childByCode = new HashMap<>();
        for (FieldRow f : childFields) {
            childByCode.put(f.getCode(), f);
        }
        String foreignKey = props.path("foreignKey").asText("");
        if (foreignKey.isBlank()) {
            errors.add("子表「" + label + "」未指定外键字段");
        } else if (!childByCode.containsKey(foreignKey)) {
            errors.add("子表「" + label + "」的外键字段 " + foreignKey + " 不在子实体中");
        }
        JsonNode columns = props.get("columns");
        if (columns == null || !columns.isArray() || columns.size() == 0) {
            errors.add("子表「" + label + "」至少配置一列");
            return;
        }
        if (columns.size() > MAX_SUBTABLE_COLUMNS) {
            errors.add("子表「" + label + "」最多 " + MAX_SUBTABLE_COLUMNS + " 列");
            return;
        }
        Set<String> seen = new HashSet<>();
        for (JsonNode col : columns) {
            String cf = col.path("field").asText("");
            if (cf.isBlank()) {
                errors.add("子表「" + label + "」存在缺少 field 的列");
            } else if (!childByCode.containsKey(cf)) {
                errors.add("子表「" + label + "」的列 " + cf + " 不在子实体中");
            } else if (!seen.add(cf)) {
                errors.add("子表「" + label + "」的列 " + cf + " 重复");
            } else {
                validateSubColumnControl(label, cf, col, errors);
            }
        }
    }

    /** 列控件的可选校验：control 必须在白名单，select 必须带合法的 dictCode。 */
    private void validateSubColumnControl(String label, String field, JsonNode col, List<String> errors) {
        String control = col.path("control").asText("");
        if (control.isBlank()) {
            return;
        }
        if (!SUBTABLE_CONTROLS.contains(control)) {
            errors.add("子表「" + label + "」的列 " + field + " 控件 " + control + " 不支持");
            return;
        }
        String dictCode = col.path("dictCode").asText("");
        if ("select".equals(control)) {
            if (dictCode.isBlank()) {
                errors.add("子表「" + label + "」的列 " + field + " 为下拉控件但未指定字典编码");
            } else if (!CODE_PATTERN.matcher(dictCode).matches()) {
                errors.add("子表「" + label + "」的列 " + field + " 字典编码 " + dictCode + " 格式不合法");
            }
        } else if (!dictCode.isBlank() && !CODE_PATTERN.matcher(dictCode).matches()) {
            errors.add("子表「" + label + "」的列 " + field + " 字典编码 " + dictCode + " 格式不合法");
        }
    }

    /** 联动规则：target/action/when 三项都必须指向实体里真实存在的字段。 */
    private void validateRules(JsonNode rules, Map<String, FieldRow> byCode, List<String> errors) {
        if (rules == null || rules.isNull()) {
            return;
        }
        if (!rules.isArray()) {
            errors.add("rules 必须是数组");
            return;
        }
        if (rules.size() > MAX_RULES) {
            errors.add("联动规则最多 " + MAX_RULES + " 条");
            return;
        }
        int i = 0;
        for (JsonNode rule : rules) {
            i++;
            String target = rule.path("target").asText("");
            if (target.isBlank() || !byCode.containsKey(target)) {
                errors.add("第 " + i + " 条规则的目标字段 " + (target.isBlank() ? "(空)" : target) + " 不在实体中");
            }
            String action = rule.path("action").asText("").toUpperCase();
            if (!RULE_ACTIONS.contains(action)) {
                errors.add("第 " + i + " 条规则的动作 " + action + " 不合法");
            }
            JsonNode when = rule.get("when");
            if (when == null || !when.isArray() || when.size() == 0) {
                errors.add("第 " + i + " 条规则缺少 when 条件");
                continue;
            }
            if (when.size() > MAX_WHEN) {
                errors.add("第 " + i + " 条规则的 when 条件最多 " + MAX_WHEN + " 个");
                continue;
            }
            int j = 0;
            for (JsonNode cond : when) {
                j++;
                String field = cond.path("field").asText("");
                if (field.isBlank() || !byCode.containsKey(field)) {
                    errors.add("第 " + i + " 条规则第 " + j + " 个条件的字段 " + (field.isBlank() ? "(空)" : field) + " 不在实体中");
                }
                String op = cond.path("op").asText("");
                if (!RULE_OPS.contains(op)) {
                    errors.add("第 " + i + " 条规则第 " + j + " 个条件的操作符 " + op + " 不合法");
                } else if (!"isnull".equals(op) && !"notnull".equals(op)) {
                    String value = cond.path("value").asText("");
                    if (value.isBlank()) {
                        errors.add("第 " + i + " 条规则第 " + j + " 个条件缺少比较值");
                    }
                }
            }
        }
    }

    /** 字段类型到组件类型的映射（与前端 FormRenderer 保持一致）。 */
    public static String componentOf(String dataType) {
        String type = dataType == null ? "STRING" : dataType.toUpperCase();
        switch (type) {
            case "TEXT":
                return "textarea";
            case "INT":
            case "BIGINT":
                return "number";
            case "DECIMAL":
                return "amount";
            case "BOOL":
                return "switch";
            case "DATE":
                return "date";
            case "DATETIME":
                return "datetime";
            case "DICT":
            case "REF":
                return "select";
            default:
                return "input";
        }
    }

    private EntityRow requireEntity(Long tenantId, Long entityId) {
        if (entityId == null || entityId <= 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请指定实体");
        }
        EntityRow entity = entityMapper.findById(tenantId, entityId);
        if (entity == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "实体不存在");
        }
        return entity;
    }

    private String normalizeCode(String code) {
        String value = code == null ? "" : code.trim();
        if (!CODE_PATTERN.matcher(value).matches()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "表单编码需小写字母开头，2~41 位字母数字下划线");
        }
        return value;
    }

    private String requireName(String name) {
        String value = name == null ? "" : name.trim();
        if (value.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请填写表单名称");
        }
        if (value.length() > 128) {
            throw new BizException(ErrorCode.BAD_REQUEST, "表单名称不能超过 128 字");
        }
        return value;
    }

    private String normalizeMode(String mode) {
        String value = mode == null || mode.isBlank() ? "CREATE" : mode.trim().toUpperCase();
        if (!MODES.contains(value)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "表单模式只能是 CREATE / EDIT / VIEW");
        }
        return value;
    }
}
