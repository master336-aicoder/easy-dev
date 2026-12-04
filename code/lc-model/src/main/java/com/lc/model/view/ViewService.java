package com.lc.model.view;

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

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 视图配置：列表视图的列显隐、列宽、默认排序与分页。
 * 视图只描述“怎么看”，不存业务数据；运行时数据接口按视图列取数即可。
 */
@Service
public class ViewService {

    private static final Pattern CODE = Pattern.compile("^[a-z][a-z0-9_]{1,40}$");
    private static final Set<String> TYPES = Set.of("LIST");
    private static final Set<String> SORT_DIRS = Set.of("asc", "desc");
    private static final Set<String> FILTER_OPS = Set.of(
            "eq", "ne", "like", "gt", "ge", "lt", "le", "in", "isnull", "notnull");
    private static final int MAX_COLUMNS = 50;
    private static final int MAX_FILTERS = 10;
    /** 或条件组：组间 OR、组内 AND，最多 5 组、每组 10 条。 */
    private static final int MAX_OR_GROUPS = 5;
    private static final int MAX_GROUP_FILTERS = 10;
    /** 筛选值可引用的上下文变量。 */
    private static final Set<String> CONTEXT_VARS = Set.of(
            "currentUserId", "currentUsername", "currentDeptId", "today");

    private final ViewMapper viewMapper;
    private final EntityMapper entityMapper;
    private final AdminGuard adminGuard;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public ViewService(ViewMapper viewMapper, EntityMapper entityMapper, AdminGuard adminGuard) {
        this.viewMapper = viewMapper;
        this.entityMapper = entityMapper;
        this.adminGuard = adminGuard;
    }

    public record ViewDetail(ViewRow view, String configJson) {
    }

    public record ViewForm(String code, String name, String type, String configJson, Integer isDefault) {
    }

    public List<ViewRow> list(Long entityId, String keyword) {
        Long tenantId = UserContext.tenantId();
        requireEntity(tenantId, entityId);
        return viewMapper.list(tenantId, entityId, keyword == null ? null : keyword.trim());
    }

    public ViewDetail detail(Long id) {
        Long tenantId = UserContext.tenantId();
        ViewRow row = viewMapper.findById(tenantId, id);
        if (row == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "视图不存在");
        }
        return new ViewDetail(row, viewMapper.findConfig(tenantId, id));
    }

    /** 运行时取视图配置：停用视图不可用。 */
    public String config(Long id) {
        Long tenantId = UserContext.tenantId();
        ViewRow row = viewMapper.findById(tenantId, id);
        if (row == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "视图不存在");
        }
        if (row.status() != null && row.status() == 0) {
            throw new BizException(ErrorCode.BIZ_ERROR, "视图已停用");
        }
        String json = viewMapper.findConfig(tenantId, id);
        return json == null ? "" : json;
    }

    @Transactional
    public Long create(Long entityId, ViewForm form) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        Long userId = UserContext.require().userId();
        EntityRow entity = requireEntity(tenantId, entityId);

        String code = normalizeCode(form.code());
        String type = normalizeType(form.type());
        if (viewMapper.countByCode(tenantId, entityId, code) > 0) {
            throw new BizException(ErrorCode.DATA_DUPLICATED, "视图编码重复：" + code);
        }

        String config = form.configJson();
        if (config == null || config.isBlank()) {
            config = buildDefaultConfig(entityId);
        } else {
            validateConfig(entityId, config);
        }

        int isDefault = normalizeIsDefault(form.isDefault());
        ViewCommand cmd = new ViewCommand();
        cmd.setTenantId(tenantId);
        cmd.setAppId(entity.appId());
        cmd.setEntityId(entityId);
        cmd.setCode(code);
        cmd.setName(requireName(form.name()));
        cmd.setType(type);
        cmd.setConfigJson(config);
        cmd.setIsDefault(isDefault);
        cmd.setStatus(1);
        cmd.setCreatedBy(userId);
        cmd.setUpdatedBy(userId);
        if (isDefault == 1) {
            viewMapper.clearDefault(tenantId, entityId, userId);
        }
        viewMapper.insert(cmd);
        return cmd.getId();
    }

    @Transactional
    public void update(Long id, ViewForm form) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        Long userId = UserContext.require().userId();
        ViewRow row = viewMapper.findById(tenantId, id);
        if (row == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "视图不存在");
        }
        String config = form.configJson();
        if (config != null && !config.isBlank()) {
            validateConfig(row.entityId(), config);
        }
        int isDefault = form.isDefault() == null ? (row.isDefault() == null ? 0 : row.isDefault())
                : normalizeIsDefault(form.isDefault());
        ViewCommand cmd = new ViewCommand();
        cmd.setTenantId(tenantId);
        cmd.setId(id);
        cmd.setName(requireName(form.name()));
        cmd.setType(normalizeType(form.type()));
        cmd.setConfigJson(config == null || config.isBlank() ? viewMapper.findConfig(tenantId, id) : config);
        cmd.setIsDefault(isDefault);
        cmd.setUpdatedBy(userId);
        if (isDefault == 1) {
            viewMapper.clearDefault(tenantId, row.entityId(), userId);
        }
        viewMapper.update(cmd);
    }

    /** 设为默认视图：同一实体下只保留一个。 */
    @Transactional
    public void setDefault(Long id) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        Long userId = UserContext.require().userId();
        ViewRow row = viewMapper.findById(tenantId, id);
        if (row == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "视图不存在");
        }
        if (row.status() != null && row.status() == 0) {
            throw new BizException(ErrorCode.BIZ_ERROR, "视图已停用，不能设为默认");
        }
        viewMapper.clearDefault(tenantId, row.entityId(), userId);
        ViewCommand cmd = new ViewCommand();
        cmd.setTenantId(tenantId);
        cmd.setId(id);
        cmd.setName(row.name());
        cmd.setType(row.type());
        cmd.setConfigJson(viewMapper.findConfig(tenantId, id));
        cmd.setIsDefault(1);
        cmd.setUpdatedBy(userId);
        viewMapper.update(cmd);
    }

    public void updateStatus(Long id, Integer status) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        Long userId = UserContext.require().userId();
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "状态只能是 0 或 1");
        }
        if (viewMapper.findById(tenantId, id) == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "视图不存在");
        }
        viewMapper.updateStatus(tenantId, id, status, userId);
    }

    public void delete(Long id) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        Long userId = UserContext.require().userId();
        if (viewMapper.findById(tenantId, id) == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "视图不存在");
        }
        viewMapper.logicDelete(tenantId, id, userId);
    }

    /** 默认配置：实体全部字段按顺序作为列，名称取字段中文名，前 6 列可见。 */
    public String buildDefaultConfig(Long entityId) {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("viewVersion", "1.0");
        ArrayNode columns = root.putArray("columns");
        int index = 0;
        for (FieldRow f : entityMapper.listFields(entityId)) {
            ObjectNode col = columns.addObject();
            col.put("field", f.getCode());
            col.put("label", f.getName());
            col.put("visible", index < 6);
            col.put("width", 160);
            col.put("sortable", true);
            index++;
        }
        ObjectNode sort = root.putObject("sort");
        sort.put("field", "id");
        sort.put("order", "desc");
        root.put("pageSize", 20);
        root.putArray("filters");
        return root.toString();
    }

    /** 校验配置：列必须是实体已有字段，宽度与分页在合理区间。 */
    public void validateConfig(Long entityId, String configJson) {
        JsonNode root;
        try {
            root = objectMapper.readTree(configJson);
        } catch (Exception e) {
            throw new BizException(ErrorCode.BAD_REQUEST, "视图配置不是合法 JSON");
        }
        if (root == null || !root.isObject()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "视图配置必须是 JSON 对象");
        }
        Map<String, String> types = new LinkedHashMap<>();
        for (FieldRow f : entityMapper.listFields(entityId)) {
            types.put(f.getCode(), f.getDataType());
        }
        JsonNode columns = root.get("columns");
        if (columns == null || !columns.isArray() || columns.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "视图配置必须包含 columns 数组");
        }
        if (columns.size() > MAX_COLUMNS) {
            throw new BizException(ErrorCode.BAD_REQUEST, "列数量不能超过 " + MAX_COLUMNS);
        }
        Set<String> seen = new LinkedHashSet<>();
        for (JsonNode col : columns) {
            String field = col.path("field").asText("");
            if (field.isBlank()) {
                throw new BizException(ErrorCode.BAD_REQUEST, "列的 field 不能为空");
            }
            if (!types.containsKey(field)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "字段 " + field + " 不在实体中");
            }
            if (!seen.add(field)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "字段 " + field + " 重复配置");
            }
            if (col.has("width")) {
                int width = col.path("width").asInt(0);
                if (width < 60 || width > 800) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "字段 " + field + " 的列宽必须在 60~800 之间");
                }
            }
        }
        JsonNode sort = root.get("sort");
        if (sort != null && sort.isObject()) {
            String field = sort.path("field").asText("");
            if (!field.isBlank() && !"id".equals(field) && !types.containsKey(field)) {
                throw new BizException(ErrorCode.BAD_REQUEST, "排序字段 " + field + " 不在实体中");
            }
            String order = sort.path("order").asText("asc");
            if (!SORT_DIRS.contains(order.toLowerCase())) {
                throw new BizException(ErrorCode.BAD_REQUEST, "排序方向只能是 asc 或 desc");
            }
        }
        if (root.has("pageSize")) {
            int size = root.path("pageSize").asInt(20);
            if (size < 5 || size > 200) {
                throw new BizException(ErrorCode.BAD_REQUEST, "每页条数必须在 5~200 之间");
            }
        }
        JsonNode filters = root.get("filters");
        if (filters != null && !filters.isNull()) {
            if (!filters.isArray()) {
                throw new BizException(ErrorCode.BAD_REQUEST, "视图筛选条件 filters 必须是数组");
            }
            if (filters.size() > MAX_FILTERS) {
                throw new BizException(ErrorCode.BAD_REQUEST, "筛选条件不能超过 " + MAX_FILTERS + " 条");
            }
            for (JsonNode f : filters) {
                validateFilterNode(f, types);
            }
        }
        validateOrGroups(root.get("orGroups"), types);
    }

    /** 或条件组：[[cond, cond], [cond]]，组间 OR、组内 AND，与基础 filters 之间仍为 AND。 */
    private void validateOrGroups(JsonNode groups, Map<String, String> types) {
        if (groups == null || groups.isNull()) {
            return;
        }
        if (!groups.isArray()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "或条件组 orGroups 必须是数组");
        }
        if (groups.size() > MAX_OR_GROUPS) {
            throw new BizException(ErrorCode.BAD_REQUEST, "或条件组不能超过 " + MAX_OR_GROUPS + " 组");
        }
        for (JsonNode group : groups) {
            if (!group.isArray()) {
                throw new BizException(ErrorCode.BAD_REQUEST, "每个或条件组必须是条件数组");
            }
            if (group.isEmpty()) {
                throw new BizException(ErrorCode.BAD_REQUEST, "或条件组不能为空");
            }
            if (group.size() > MAX_GROUP_FILTERS) {
                throw new BizException(ErrorCode.BAD_REQUEST, "每组筛选条件不能超过 " + MAX_GROUP_FILTERS + " 条");
            }
            for (JsonNode f : group) {
                validateFilterNode(f, types);
            }
        }
    }

    /** 单条筛选条件：字段必须在实体中，操作符在枚举内，值支持 ${var} 上下文变量。 */
    private void validateFilterNode(JsonNode f, Map<String, String> types) {
        if (!f.isObject()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "筛选条件必须是对象");
        }
        String field = f.path("field").asText("").trim();
        if (field.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "筛选条件的 field 不能为空");
        }
        if (!"id".equals(field) && !types.containsKey(field)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "筛选字段 " + field + " 不在实体中");
        }
        String op = f.path("op").asText("eq").trim().toLowerCase();
        if (!FILTER_OPS.contains(op)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "不支持的筛选操作符：" + op);
        }
        if ("isnull".equals(op) || "notnull".equals(op)) {
            return;
        }
        String value = f.path("value").asText("");
        if (value.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "筛选字段 " + field + " 的值不能为空");
        }
        String var = extractVar(value.trim());
        if (var != null && !CONTEXT_VARS.contains(var)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "不支持的上下文变量：" + var);
        }
    }

    /** 值为 ${xxx} 时返回变量名；不是变量表达式返回 null。 */
    private String extractVar(String value) {
        if (value.length() > 3 && value.startsWith("${") && value.endsWith("}")) {
            return value.substring(2, value.length() - 1).trim();
        }
        return null;
    }

    private EntityRow requireEntity(Long tenantId, Long entityId) {
        if (entityId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "实体不能为空");
        }
        EntityRow entity = entityMapper.findById(tenantId, entityId);
        if (entity == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "实体不存在");
        }
        return entity;
    }

    private String normalizeCode(String code) {
        String value = code == null ? "" : code.trim();
        if (!CODE.matcher(value).matches()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "视图编码需以小写字母开头，仅含小写字母、数字、下划线，长度 2~41");
        }
        return value;
    }

    private String normalizeType(String type) {
        String value = type == null || type.isBlank() ? "LIST" : type.trim().toUpperCase();
        if (!TYPES.contains(value)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "视图类型只支持 LIST");
        }
        return value;
    }

    private int normalizeIsDefault(Integer value) {
        if (value == null) {
            return 0;
        }
        if (value != 0 && value != 1) {
            throw new BizException(ErrorCode.BAD_REQUEST, "是否默认只能是 0 或 1");
        }
        return value;
    }

    private String requireName(String name) {
        String value = name == null ? "" : name.trim();
        if (value.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "视图名称不能为空");
        }
        if (value.length() > 100) {
            throw new BizException(ErrorCode.BAD_REQUEST, "视图名称不能超过 100 个字符");
        }
        return value;
    }
}