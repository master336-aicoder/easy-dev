-- 运行时数据管理菜单（挂在「应用设计」目录下）
INSERT INTO lc_menu (id, tenant_id, parent_id, code, name, type, path, icon, sort, visible, status)
SELECT 106, 1, 1, 'design:data', '数据管理', 'PAGE', '/design/data', 'Grid', 6, 1, 1
WHERE NOT EXISTS (SELECT 1 FROM (SELECT code FROM lc_menu) t WHERE t.code = 'design:data');

-- 授权给管理员角色
INSERT INTO lc_role_menu (role_id, menu_id)
SELECT r.id, m.id
FROM lc_role r, lc_menu m
WHERE r.code = 'ADMIN' AND m.code = 'design:data'
  AND NOT EXISTS (SELECT 1 FROM (SELECT role_id, menu_id FROM lc_role_menu) x
                  WHERE x.role_id = r.id AND x.menu_id = m.id);