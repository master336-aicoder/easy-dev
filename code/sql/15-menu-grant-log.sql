-- 第二十二批：菜单授权治理
-- 1) 新增菜单授权变更审计表 lc_menu_grant_log：记录菜单授权前后角色集合、操作人
-- 2) 同一张表也承载 ADMIN 越权放行审计（action = ADMIN_BYPASS），此时 menu_id 可能为空

CREATE TABLE IF NOT EXISTS `lc_menu_grant_log` (
  `id` bigint NOT NULL,
  `tenant_id` bigint NOT NULL,
  `menu_id` bigint DEFAULT NULL,
  `page_id` bigint DEFAULT NULL,
  `page_code` varchar(80) DEFAULT NULL,
  `page_name` varchar(128) DEFAULT NULL,
  `action` varchar(20) NOT NULL COMMENT 'MENU_GRANT / MENU_CREATE / MENU_HIDE / ADMIN_BYPASS',
  `before_role_ids` varchar(500) DEFAULT NULL,
  `after_role_ids` varchar(500) DEFAULT NULL,
  `operator_id` bigint DEFAULT NULL,
  `operator_name` varchar(64) DEFAULT NULL,
  `remark` varchar(255) DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_menu_grant_page` (`tenant_id`, `page_id`, `id`),
  KEY `idx_menu_grant_menu` (`tenant_id`, `menu_id`, `id`),
  KEY `idx_menu_grant_action` (`tenant_id`, `action`, `id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='菜单授权变更与越权放行审计';

-- 主键自增，基址 7.1e12，保证 id 在 JS 安全整数范围内
ALTER TABLE `lc_menu_grant_log` MODIFY `id` bigint NOT NULL AUTO_INCREMENT;
ALTER TABLE `lc_menu_grant_log` AUTO_INCREMENT = 7100000000000;
