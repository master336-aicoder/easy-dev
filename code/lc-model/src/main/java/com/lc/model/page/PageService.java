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
    private static final int MAX_ROLES = 50;

    private final PageMapper pageMapper;
    private final PageMenuMapper pageMenuMapper;
    private final EntityMapper entityMapper;
    private final ViewMapper viewMapper;
    private final FormMapper formMapper;
    private final PageAccessMapper pageAccessMapper;
    private final MenuGrantLogMapper menuGrantLogMapper;
    private final AdminGuard adminGuard;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public PageService(PageMapper pageMapper, PageMenuMapper pageMenuMapper, EntityMapper entityMapper,
                       ViewMapper viewMapper, FormMapper formMapper, PageAccessMapper pageAccessMapper,
                       MenuGrantLogMapper menuGrantLogMapper, AdminGuard adminGuard) {
        this.pageMapper = pageMapper;
        this.pageMenuMapper = pageMenuMapper;
        this.entityMapper = entityMapper;
        this.viewMapper = viewMapper;
        this.formMapper = formMapper;
        this.adminGuard = adminGuard;
        this.pageAccessMapper = pageAccessMapper;
        this.menuGrantLogMapper = menuGrantLogMapper;
    }

    public record PageDetail(PageRow page, String configJson) {
    }

    public record PageForm(String code, String name, String type, Long viewId, Long formId,
                           String configJson, String remark) {
    }

    /** 页面菜单的实际授权角色，供设计器回显。menuId 为 null 表示尚未挂菜单。 */
    public record MenuGrant(Long menuId, Long parentId, Integer visible, List<Long> roleIds) {
    }

    public MenuGrant menuGrant(Long pageId) {
        Long tenantId = UserContext.tenantId();
        PageRow row = pageMapper.findById(tenantId, pageId);
        if (row == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "页面不存在");
        }
        PageMenuRow menu = pageMenuMapper.findByCode(tenantId, "page_" + row.code());
        if (menu == null) {
            return new MenuGrant(null, null, 0, List.of());
        }
        return new MenuGrant(menu.id(), menu.parentId(), menu.visible(),
                pageMenuMapper.listRoleIdsByMenu(menu.id()));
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
        requirePageAccess(tenantId, row);
        return new PageDetail(row, pageMapper.findConfig(tenantId, row.id()));
    }

    /**
     * 页面访问强校验：ADMIN 直接放行；其余账号要求页面已挂菜单且角色被授权。
     * 未挂菜单的页面一律拒绝，避免直接输 URL 绕过菜单权限。
     */
    private void requirePageAccess(Long tenantId, PageRow row) {
        UserContext.LoginUser user = UserContext.require();
        Long menuId = pageAccessMapper.findPageMenuId(tenantId, "page_" + row.code());
        boolean granted = menuId != null && pageAccessMapper.countGranted(user.userId(), menuId) > 0;
        if (user.roles() != null && user.roles().contains("ADMIN")) {
            if (!granted) {
                menuGrantLogMapper.insert(tenantId, menuId, row.id(), row.code(), row.name(), "ADMIN_BYPASS",
                        null, null, user.userId(), user.username(),
                        menuId == null ? "页面未挂菜单，管理员放行" : "菜单未授权，管理员放行");
            }
            return;
        }
        if (menuId == null) {
            throw new BizException(ErrorCode.FORBIDDEN,
                    "页面「" + row.name() + "」还没有挂菜单，暂不能访问；请先在页面设计器里启用菜单并授权角色");
        }
        if (!granted) {
            throw new BizException(ErrorCode.FORBIDDEN, "当前账号的角色没有页面「" + row.name() + "」的访问权限");
        }
    }

    /** 菜单授权变更记录（最近 100 条）。 */
    public List<MenuGrantLogRow> menuGrantLogs(Long pageId) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        PageRow row = pageMapper.findById(tenantId, pageId);
        if (row == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "页面不存在");
        }
        return menuGrantLogMapper.listByPage(tenantId, pageId);
    }

    /** ADMIN 越权放行记录（最近 100 条）：本应被拒却因管理员身份放行的页面访问。 */
    public List<MenuGrantLogRow> adminBypassLogs() {
        adminGuard.requireAdmin();
        return menuGrantLogMapper.listBypass(UserContext.tenantId());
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
            validateConfig(tenantId, config);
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
        syncMenu(tenantId, cmd.getId(), code, cmd.getName(), config, true);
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
            validateConfig(tenantId, config);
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
        syncMenu(tenantId, id, row.code(), cmd.getName(), cmd.getConfigJson(), row.status() != null && row.status() == 1);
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
        PageRow row = pageMapper.findById(tenantId, id);
        if (row != null) {
            syncMenu(tenantId, id, row.code(), row.name(), pageMapper.findConfig(tenantId, id), status == 1);
        }
    }

    public void delete(Long id) {
        adminGuard.requireAdmin();
        Long tenantId = UserContext.tenantId();
        Long userId = UserContext.require().userId();
        PageRow row = pageMapper.findById(tenantId, id);
        if (row == null) {
            throw new BizException(ErrorCode.DATA_NOT_FOUND, "页面不存在");
        }
        String config = pageMapper.findConfig(tenantId, id);
        pageMapper.logicDelete(tenantId, id, userId);
        syncMenu(tenantId, id, row.code(), row.name(), config, false);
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

    /**
     * 页面挂菜单：配置里 menu.enabled = true 时写入（或更新）一条 PAGE 菜单并授权 ADMIN；
     * 页面停用、删除或关闭挂载时只隐藏菜单，不删行，便于再次启用。
     */
    private void syncMenu(Long tenantId, Long pageId, String code, String pageName, String configJson,
                          boolean pageEnabled) {
        JsonNode root = null;
        try {
            if (configJson != null && !configJson.isBlank()) {
                root = objectMapper.readTree(configJson);
            }
        } catch (Exception ignored) {
            root = null;
        }
        JsonNode menu = root == null ? null : root.get("menu");
        boolean enabled = menu != null && menu.isObject() && menu.path("enabled").asBoolean(false);
        long parentId = menu != null && menu.isObject() ? menu.path("parentId").asLong(0) : 0L;
        int sort = menu != null && menu.isObject() ? menu.path("sort").asInt(90) : 90;
        String icon = menu != null && menu.isObject() && menu.path("icon").isTextual()
                ? menu.path("icon").asText() : "Menu";

        String menuCode = "page_" + code;
        List<Long> roleIds = menu != null && menu.isObject() ? readRoleIds(menu) : List.of();
        PageMenuRow existing = pageMenuMapper.findByCode(tenantId, menuCode);
        int visible = enabled && pageEnabled ? 1 : 0;

        if (existing == null) {
            if (!enabled) {
                return;
            }
            PageMenuCommand cmd = new PageMenuCommand();
            cmd.setId(pageMenuMapper.nextId());
            cmd.setTenantId(tenantId);
            cmd.setParentId(parentId);
            cmd.setCode(menuCode);
            cmd.setName(pageName);
            cmd.setPath("/page/" + code);
            cmd.setIcon(icon);
            cmd.setSort(sort);
            cmd.setVisible(visible);
            pageMenuMapper.insert(cmd);
            grantRoles(tenantId, cmd.getId(), roleIds, true);
            List<Long> after = pageMenuMapper.listRoleIdsByMenu(cmd.getId());
            writeGrantLog(tenantId, cmd.getId(), pageId, code, pageName, "MENU_CREATE", List.of(), after,
                    "页面挂菜单并初始化授权");
            return;
        }

        PageMenuCommand cmd = new PageMenuCommand();
        cmd.setTenantId(tenantId);
        cmd.setId(existing.id());
        cmd.setParentId(parentId);
        cmd.setName(pageName);
        cmd.setPath("/page/" + code);
        cmd.setIcon(icon);
        cmd.setSort(sort);
        pageMenuMapper.update(cmd);
        pageMenuMapper.updateVisible(tenantId, existing.id(), visible);
        if (enabled) {
            List<Long> before = pageMenuMapper.listRoleIdsByMenu(existing.id());
            grantRoles(tenantId, existing.id(), roleIds, true);
            List<Long> after = pageMenuMapper.listRoleIdsByMenu(existing.id());
            if (!before.equals(after)) {
                writeGrantLog(tenantId, existing.id(), pageId, code, pageName, "MENU_GRANT", before, after,
                        "页面菜单授权变更");
            }
        } else if (existing.visible() != null && existing.visible() == 1 && visible == 0) {
            writeGrantLog(tenantId, existing.id(), pageId, code, pageName, "MENU_HIDE",
                    pageMenuMapper.listRoleIdsByMenu(existing.id()), null, "页面停用或关闭挂菜单，菜单隐藏");
        }
    }

    /** 写一条菜单授权审计（角色集合用逗号分隔，空集合写 null）。 */
    private void writeGrantLog(Long tenantId, Long menuId, Long pageId, String pageCode, String pageName,
                               String action, List<Long> before, List<Long> after, String remark) {
        UserContext.LoginUser user = UserContext.get();
        menuGrantLogMapper.insert(tenantId, menuId, pageId, pageCode, pageName, action,
                joinIds(before), joinIds(after),
                user == null ? null : user.userId(),
                user == null ? null : user.username(), remark);
    }

    private String joinIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (Long id : ids) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(id);
        }
        return sb.toString();
    }

    /** 读 menu.roleIds：只收正整数，去重，单边上限 50 个。 */
    private List<Long> readRoleIds(JsonNode menu) {
        JsonNode node = menu.get("roleIds");
        if (node == null || !node.isArray()) {
            return List.of();
        }
        LinkedHashSet<Long> set = new LinkedHashSet<>();
        for (JsonNode item : node) {
            long id = item.asLong(0);
            if (id > 0) {
                set.add(id);
            }
            if (set.size() >= MAX_ROLES) {
                break;
            }
        }
        return List.copyOf(set);
    }

    /**
     * 按页面配置收敛菜单授权：目标集合 = ADMIN + 配置里选中的角色。
     * 已有但不在目标集合的授权会被撤销（页面菜单的可见范围以页面配置为准）。
     * 每个角色同时补上祖先目录，否则子菜单会被当成顶级菜单。
     */
    private void grantRoles(Long tenantId, Long menuId, List<Long> roleIds, boolean cascadeAncestor) {
        Long adminRoleId = pageMenuMapper.findAdminRoleId(tenantId);
        LinkedHashSet<Long> target = new LinkedHashSet<>();
        if (adminRoleId != null) {
            target.add(adminRoleId);
        }
        target.addAll(roleIds);

        List<Long> current = pageMenuMapper.listRoleIdsByMenu(menuId);
        for (Long roleId : current) {
            if (!target.contains(roleId)) {
                pageMenuMapper.revokeRole(roleId, menuId);
            }
        }
        for (Long roleId : target) {
            pageMenuMapper.grantRole(roleId, menuId);
            if (cascadeAncestor) {
                grantAncestors(tenantId, menuId, roleId);
            }
        }
    }

    /** 向上逐级授权目录（parent_id = 0 为根，跳过），最深 20 层防环。 */
    private void grantAncestors(Long tenantId, Long menuId, Long roleId) {
        Long parentId = pageMenuMapper.findParentId(tenantId, menuId);
        int guard = 0;
        while (parentId != null && parentId > 0 && guard++ < 20) {
            pageMenuMapper.grantRole(roleId, parentId);
            parentId = pageMenuMapper.findParentId(tenantId, parentId);
        }
    }

    /** 校验 menu 配置段：父菜单必须是启用的目录，排序 0~999，图标不超过 64 字符。 */
    private void validateMenu(Long tenantId, JsonNode root) {
        JsonNode menu = root.get("menu");
        if (menu == null || menu.isNull()) {
            return;
        }
        if (!menu.isObject()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "menu 必须是 JSON 对象");
        }
        long parentId = menu.path("parentId").asLong(0);
        if (parentId < 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "父菜单不合法");
        }
        if (parentId > 0 && pageMenuMapper.countDir(tenantId, parentId) == 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "父菜单不存在或不是启用的目录");
        }
        if (menu.has("sort")) {
            int sort = menu.path("sort").asInt(0);
            if (sort < 0 || sort > 999) {
                throw new BizException(ErrorCode.BAD_REQUEST, "菜单排序必须在 0~999 之间");
            }
        }
        JsonNode icon = menu.get("icon");
        if (icon != null && icon.isTextual() && icon.asText().length() > 64) {
            throw new BizException(ErrorCode.BAD_REQUEST, "菜单图标不能超过 64 个字符");
        }
        validateRoleIds(tenantId, menu);
    }

    /** menu.roleIds：必须是数组、只收正整数、去重后不超过 50 个，且每个角色存在且启用。 */
    private void validateRoleIds(Long tenantId, JsonNode menu) {
        JsonNode node = menu.get("roleIds");
        if (node == null || node.isNull()) {
            return;
        }
        if (!node.isArray()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "menu.roleIds 必须是数组");
        }
        LinkedHashSet<Long> set = new LinkedHashSet<>();
        for (JsonNode item : node) {
            if (!item.isIntegralNumber() || item.asLong() <= 0) {
                throw new BizException(ErrorCode.BAD_REQUEST, "menu.roleIds 只能包含正整数角色 id");
            }
            set.add(item.asLong());
        }
        if (set.size() > MAX_ROLES) {
            throw new BizException(ErrorCode.BAD_REQUEST, "菜单授权角色不能超过 " + MAX_ROLES + " 个");
        }
        for (Long roleId : set) {
            if (pageMenuMapper.countRole(tenantId, roleId) == 0) {
                throw new BizException(ErrorCode.BAD_REQUEST, "角色不存在或已停用：" + roleId);
            }
        }
    }

    /** 校验页面配置：只做区间与枚举白名单，未知键原样保留。 */
    public void validateConfig(Long tenantId, String configJson) {
        JsonNode root;
        try {
            root = objectMapper.readTree(configJson);
        } catch (Exception e) {
            throw new BizException(ErrorCode.BAD_REQUEST, "页面配置不是合法 JSON");
        }
        if (root == null || !root.isObject()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "页面配置必须是 JSON 对象");
        }
        validateMenu(tenantId, root);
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