-- 第九批：把页面挂到菜单，运行时按编码渲染
-- 1. 演示页面：客户管理（列表页，绑定客户简表视图 + 客户档案表单）
INSERT INTO lc_page (tenant_id, app_id, entity_id, code, name, type, view_id, form_id, config_json, remark, status, created_by, updated_by)
SELECT e.tenant_id, e.app_id, e.id, 'customer_list_page', '客户管理', 'LIST', 6, 3,
       JSON_OBJECT(
         'pageVersion', '1.0',
         'title', '客户管理',
         'showSearch', TRUE,
         'searchPlaceholder', '搜索客户名称或电话',
         'showCreate', TRUE,
         'showEdit', TRUE,
         'showDelete', TRUE,
         'pageSize', 20,
         'rowActions', JSON_ARRAY('edit', 'delete', 'view')
       ),
       '运行时演示页面：客户列表 + 客户档案表单', 1, 1001, 1001
FROM lc_entity e
WHERE e.id = 6 AND e.deleted = 0
  AND NOT EXISTS (SELECT 1 FROM lc_page p WHERE p.tenant_id = e.tenant_id AND p.app_id = e.app_id AND p.code = 'customer_list_page' AND p.deleted = 0);

-- 2. 菜单：业务办理 -> 客户管理
INSERT INTO lc_menu (id, tenant_id, parent_id, code, name, type, path, component, icon, perm, sort, visible, status)
SELECT 205, 1, 2, 'run_customer', '客户管理', 'PAGE', '/page/customer_list_page', NULL, 'User', 'run:customer', 5, 1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM lc_menu WHERE id = 205);

-- 3. ADMIN 授权
INSERT INTO lc_role_menu (role_id, menu_id)
SELECT 1, 205 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM lc_role_menu WHERE role_id = 1 AND menu_id = 205);
