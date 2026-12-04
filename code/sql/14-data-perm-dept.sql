-- 第十九/二十批：数据权限行级范围扩展到部门（DEPT / DEPT_SUB）+ 变更审计
-- 1) lc_data_perm.row_scope 增加 DEPT / DEPT_SUB 取值（列类型不变，无需 ALTER）
-- 2) 新增权限变更审计表 lc_data_perm_log

CREATE TABLE IF NOT EXISTS `lc_data_perm_log` (
  `id` bigint NOT NULL,
  `tenant_id` bigint NOT NULL,
  `perm_id` bigint NOT NULL,
  `entity_id` bigint NOT NULL,
  `role_id` bigint NOT NULL,
  `action` varchar(16) NOT NULL COMMENT 'CREATE/UPDATE/DELETE',
  `row_scope` varchar(20) DEFAULT NULL,
  `read_fields` text,
  `write_fields` text,
  `status` tinyint DEFAULT NULL,
  `operator_id` bigint DEFAULT NULL,
  `operator_name` varchar(64) DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_perm_log_entity` (`tenant_id`, `entity_id`, `id`),
  KEY `idx_perm_log_perm` (`tenant_id`, `perm_id`, `id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数据权限变更审计';