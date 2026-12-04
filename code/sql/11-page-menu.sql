-- 11-page-menu.sql
-- 第十批：页面设计器自动挂菜单。把存量演示页面切换为「配置驱动菜单」，
-- 并清掉第九批用 SQL 手工插入的 205 菜单，避免同一页面出现两条菜单。
-- 幂等：可重复执行。

-- 1) 给客户管理页面补上 menu 配置（挂到「业务办理」下，排序 5）
UPDATE lc_page
SET config_json = JSON_SET(
        config_json,
        '$.menu',
        CAST('{"enabled": true, "parentId": 2, "sort": 5, "icon": "Menu"}' AS JSON)
    )
WHERE code = 'customer_list_page'
  AND deleted = 0;

-- 2) 删除手工插入的 205 菜单及其角色授权
DELETE FROM lc_role_menu WHERE menu_id = 205;
DELETE FROM lc_menu WHERE id = 205;

-- 3) 清理第十批接口验证遗留的演示菜单
DELETE FROM lc_role_menu WHERE menu_id IN (SELECT id FROM lc_menu WHERE code = 'page_menu_sync_demo');
DELETE FROM lc_menu WHERE code = 'page_menu_sync_demo';
