package com.lc.model.page;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lc.common.api.ErrorCode;
import com.lc.common.context.UserContext;
import com.lc.common.exception.BizException;
import com.lc.model.entity.EntityMapper;
import com.lc.model.entity.EntityRow;
import com.lc.model.form.FormRow;
import com.lc.model.form.FormMapper;
import com.lc.model.security.AdminGuard;
import com.lc.model.view.ViewRow;
import com.lc.model.view.ViewMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 页面配置：把「实体 + 视图/表单」组合成一个可路由页面，并保存页面级布局与行为开关。
 * 页面不存业务数据，运行时按页面的 type 决定渲染列表还是表单。
 */
@Service
public class PageService {

    private static final Pattern CODE = Pattern.compile("^[a-z][a-z0-9_]{1,40}$");
    private static final Set<String> TYPES = Set.of("LIST", "FORM");
    private static final Set<String> ROW_ACTIONS = Set.of("edit", "delete", "view");
    private static final int MAX_TITLE = 100;

    private final PageMapper pageMapper;
    private final EntityMapper entityMapper;
    private final ViewMapper viewMapper;
    private final FormMapper formMapper;
    private final AdminGuard adminGuard;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public PageService(PageMapper pageMapper, EntityMapper entityMapper, ViewMapper viewMapper,
                       FormMapper formMapper, AdminGuard adminGuard) {
        this.pageMapper = pageMapper;
        this.entityMapper = entityMapper;
        this.viewMapper = viewMapper;
        this.formMapper = formMapper;
        this.adminGuard = adminGuard;
    }

    public record PageDetail(PageRow page, String configJson) {
    }

    public record PageForm(String code, String name, String type, Long viewId, Long formId,
                           String configJson, String remark) {
    }

    public List<PageRow> list(Long appId, Long entityId, String type, String keyword) {
        Long tenantId = UserContext.tenantId();
        String t = type == null || type.isBlank() ? null : type.trim().toUpperCase(Locale.ROOT);
        return pageMapper.list(tenantId, appId, entityId, t, keyword == null ? null : keyword.trim());
    }

    public PageDetail detail(Long id) {
        Long tenantId = UserContext.tenantId();
        PageRow row = pageMapper.findById(tenantId, id);
        if (row == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "页面不存在");
        }
        return new PageDetail(row, pageMapper.findConfig(tenantId, id));
    }

    /** 运行时按编码取页面定义：停用或已删除的页面一律不可访问。 */
    public PageDetail detailByCode(String code) {
        Long tenantId = UserContext.tenantId();
        String value = code == null ? "" : code.trim();
        if (value.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "页面编码不能为空");
        }
        PageRow row = pageMapper.findByCode(tenantId, value);
        if (row == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "页面不存在");
        }
        if (row.status() == null || row.status() != 1) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "页面已停用");
        }
        return new PageDetail(row, pageMapper.findConfig(tenantId, row.id()));
    }

    @Transactional
    public Long create(Long entityId, PageForm form) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        Long userId = UserContext.require().userId();
        EntityRow entity = requireEntity(tenantId, entityId);

        String code = normalizeCode(form.code());
        String type = normalizeType(form.type());
        if (pageMapper.countByCode(tenantId, entity.appId(), code) > 0) {
            throw new BizException(ErrorCode.DATA_DUPLICATED, "页面编码重复：" + code);
        }

        Long viewId = checkView(tenantId, entityId, form.viewId());
        Long formId = checkForm(tenantId, entityId, form.formId());
        if ("FORM".equals(type) && formId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "表单页必须绑定一张表单");
        }

        String config = form.configJson();
        if (config == null || config.isBlank()) {
            config = buildDefaultConfig(type, requireName(form.name()), formId != null);
        } else {
            validateConfig(config);
        }

        PageCommand cmd = new PageCommand();
        cmd.setTenantId(tenantId);
        cmd.setAppId(entity.appId());
        cmd.setEntityId(entityId);
        cmd.setCode(code);
        cmd.setName(requireName(form.name()));
        cmd.setType(type);
        cmd.setViewId(viewId);
        cmd.setFormId(formId);
        cmd.setConfigJson(config);
        cmd.setRemark(trimToNull(form.remark(), 255, "备注"));
        cmd.setStatus(1);
        cmd.setCreatedBy(userId);
        cmd.setUpdatedBy(userId);
        pageMapper.insert(cmd);
        return cmd.getId();
    }

    @Transactional
    public void update(Long id, PageForm form) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        Long userId = UserContext.require().userId();
        PageRow row = pageMapper.findById(tenantId, id);
        if (row == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "页面不存在");
        }
        String type = normalizeType(form.type() == null ? row.type() : form.type());
        Long viewId = checkView(tenantId, row.entityId(), form.viewId());
        Long formId = checkForm(tenantId, row.entityId(), form.formId());
        if ("FORM".equals(type) && formId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "表单页必须绑定一张表单");
        }
        String config = form.configJson();
        if (config == null || config.isBlank()) {
            config = pageMapper.findConfig(tenantId, id);
        } else {
            validateConfig(config);
        }
        PageCommand cmd = new PageCommand();
        cmd.setTenantId(tenantId);
        cmd.setId(id);
        cmd.setName(requireName(form.name()));
        cmd.setType(type);
        cmd.setViewId(viewId);
        cmd.setFormId(formId);
        cmd.setConfigJson(config == null ? "{}" : config);
        cmd.setRemark(trimToNull(form.remark(), 255, "备注"));
        cmd.setUpdatedBy(userId);
        pageMapper.update(cmd);
    }

    public void updateStatus(Long id, Integer status) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        Long userId = UserContext.require().userId();
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "状态只能是 0 或 1");
        }
        if (pageMapper.findById(tenantId, id) == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "页面不存在");
        }
        pageMapper.updateStatus(tenantId, id, status, userId);
    }

    public void delete(Long id) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        Long userId = UserContext.require().userId();
        if (pageMapper.findById(tenantId, id) == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "页面不存在");
        }
        pageMapper.logicDelete(tenantId, id, userId);
    }

    /** 默认页面配置：列表页给搜索/新增/编辑/删除开关，表单页只给宽度与标签宽度。 */
    public String buildDefaultConfig(String type, String title, boolean withForm) {
        ObjectNode root = objectMapper.createObjectNode();
        root.put("pageVersion", "1.0");
        root.put("title", title == null ? "" : title);
        if ("FORM".equals(type)) {
            root.put("width", 760);
            root.put("labelWidth", 120);
            root.put("showFooter", true);
            root.put("submitText", "保存");
            return root.toString();
        }
        root.put("showSearch", true);
        root.put("searchPlaceholder", "关键字搜索");
        root.put("showCreate", withForm);
        root.put("showEdit", true);
        root.put("showDelete", true);
        root.put("pageSize", 20);
        root.putArray("rowActions").add("edit").add("delete");
        return root.toString();
    }

    /** 校验页面配置：只做区间与枚举白名单，未知键原样保留。 */
    public void validateConfig(String configJson) {
        JsonNode root;
        try {
            root = objectMapper.readTree(configJson);
        } catch (Exception e) {
            throw new BizException(ErrorCode.BAD_REQUEST, "页面配置不是合法 JSON");
        }
        if (root == null || !root.isObject()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "页面配置必须是 JSON 对象");
        }
        JsonNode title = root.get("title");
        if (title != null && title.isTextual() && title.asText().length() > MAX_TITLE) {
            throw new BizException(ErrorCode.BAD_REQUEST, "页面标题不能超过 " + MAX_TITLE + " 个字符");
        }
        if (root.has("pageSize")) {
            int size = root.path("pageSize").asInt(20);
            if (size < 5 || size > 200) {
                throw new BizException(ErrorCode.BAD_REQUEST, "每页条数必须在 5~200 之间");
            }
        }
        if (root.has("width")) {
            int width = root.path("width").asInt(760);
            if (width < 320 || width > 1600) {
                throw new BizException(ErrorCode.BAD_REQUEST, "页面宽度必须在 320~1600 之间");
            }
        }
        if (root.has("labelWidth")) {
            int labelWidth = root.path("labelWidth").asInt(120);
            if (labelWidth < 60 || labelWidth > 300) {
                throw new BizException(ErrorCode.BAD_REQUEST, "标签宽度必须在 60~300 之间");
            }
        }
        JsonNode actions = root.get("rowActions");
        if (actions != null) {
            if (!actions.isArray()) {
                throw new BizException(ErrorCode.BAD_REQUEST, "rowActions 必须是数组");
            }
            Set<String> seen = new LinkedHashSet<>();
            for (JsonNode item : actions) {
                String action = item.asText("");
                if (!ROW_ACTIONS.contains(action)) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "行操作只支持 edit / delete / view");
                }
                if (!seen.add(action)) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "行操作 " + action + " 重复配置");
                }
            }
        }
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

    /** 视图可选；给了就必须存在且属于同一实体。 */
    private Long checkView(Long tenantId, Long entityId, Long viewId) {
        if (viewId == null || viewId == 0L) {
            return null;
        }
        ViewRow view = viewMapper.findById(tenantId, viewId);
        if (view == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "视图不存在");
        }
        if (!entityId.equals(view.entityId())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "视图不属于该实体");
        }
        return viewId;
    }

    /** 表单可选，校验方式同视图。 */
    private Long checkForm(Long tenantId, Long entityId, Long formId) {
        if (formId == null || formId == 0L) {
            return null;
        }
        FormRow form = formMapper.findById(tenantId, formId);
        if (form == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "表单不存在");
        }
        if (!entityId.equals(form.entityId())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "表单不属于该实体");
        }
        return formId;
    }

    private String normalizeCode(String code) {
        String value = code == null ? "" : code.trim();
        if (!CODE.matcher(value).matches()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "页面编码需以小写字母开头，仅含小写字母、数字、下划线，长度 2~41");
        }
        return value;
    }

    private String normalizeType(String type) {
        String value = type == null || type.isBlank() ? "LIST" : type.trim().toUpperCase(Locale.ROOT);
        if (!TYPES.contains(value)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "页面类型只支持 LIST 或 FORM");
        }
        return value;
    }

    private String requireName(String name) {
        String value = name == null ? "" : name.trim();
        if (value.isEmpty()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "页面名称不能为空");
        }
        if (value.length() > 100) {
            throw new BizException(ErrorCode.BAD_REQUEST, "页面名称不能超过 100 个字符");
        }
        return value;
    }

    private String trimToNull(String value, int max, String label) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        if (v.isEmpty()) {
            return null;
        }
        if (v.length() > max) {
            throw new BizException(ErrorCode.BAD_REQUEST, label + "不能超过 " + max + " 个字符");
        }
        return v;
    }
}