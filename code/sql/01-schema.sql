-- =============================================================
-- 低代码平台 数据库结构 v1（M1 底座）
-- 数据库：MySQL 8.0+，字符集 utf8mb4
-- 约定：
--   1. 主键统一 bigint，业务主键另设唯一索引；
--   2. 所有业务表带 tenant_id，配合租户拦截器做行级隔离；
--   3. 时间字段由数据库维护，应用层不赋值；
--   4. 表名前缀 lc_，业务表前缀 biz_。
-- =============================================================

CREATE DATABASE IF NOT EXISTS `lc_platform`
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

USE `lc_platform`;

-- -------------------------------------------------------------
-- 租户
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `lc_tenant`;
CREATE TABLE `lc_tenant` (
  `id`         bigint       NOT NULL COMMENT '租户ID',
  `code`       varchar(64)  NOT NULL COMMENT '租户编码',
  `name`       varchar(128) NOT NULL COMMENT '租户名称',
  `status`     tinyint      NOT NULL DEFAULT 1 COMMENT '状态：1启用 0停用',
  `created_at` datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tenant_code` (`code`)
) ENGINE=InnoDB COMMENT='租户';

-- -------------------------------------------------------------
-- 组织（部门）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `lc_dept`;
CREATE TABLE `lc_dept` (
  `id`         bigint       NOT NULL AUTO_INCREMENT COMMENT '部门ID',
  `tenant_id`  bigint       NOT NULL COMMENT '租户ID',
  `parent_id`  bigint       NOT NULL DEFAULT 0 COMMENT '上级部门，0为根',
  `code`       varchar(64)  NOT NULL COMMENT '部门编码',
  `name`       varchar(128) NOT NULL COMMENT '部门名称',
  `leader`     varchar(64)  DEFAULT NULL COMMENT '负责人',
  `sort`       int          NOT NULL DEFAULT 0 COMMENT '排序',
  `status`     tinyint      NOT NULL DEFAULT 1 COMMENT '状态：1启用 0停用',
  `created_at` datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dept_code` (`tenant_id`, `code`),
  KEY `idx_dept_parent` (`tenant_id`, `parent_id`)
) ENGINE=InnoDB COMMENT='组织部门';

-- -------------------------------------------------------------
-- 用户
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `lc_user`;
CREATE TABLE `lc_user` (
  `id`            bigint       NOT NULL AUTO_INCREMENT COMMENT '用户ID',
  `tenant_id`     bigint       NOT NULL COMMENT '租户ID',
  `dept_id`       bigint       DEFAULT NULL COMMENT '部门ID',
  `username`      varchar(64)  NOT NULL COMMENT '登录账号',
  `password_hash` varchar(255) NOT NULL COMMENT '密码散列，格式 pbkdf2$迭代$盐$散列',
  `display_name`  varchar(64)  NOT NULL COMMENT '显示名',
  `mobile`        varchar(32)  DEFAULT NULL COMMENT '手机号',
  `email`         varchar(128) DEFAULT NULL COMMENT '邮箱',
  `status`        tinyint      NOT NULL DEFAULT 1 COMMENT '状态：1启用 0停用',
  `fail_count`    int          NOT NULL DEFAULT 0 COMMENT '连续登录失败次数',
  `lock_until`    datetime     DEFAULT NULL COMMENT '锁定截止时间',
  `last_login_at` datetime     DEFAULT NULL COMMENT '最后登录时间',
  `created_at`    datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`    datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_username` (`tenant_id`, `username`),
  KEY `idx_user_dept` (`tenant_id`, `dept_id`)
) ENGINE=InnoDB COMMENT='用户';

-- -------------------------------------------------------------
-- 角色
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `lc_role`;
CREATE TABLE `lc_role` (
  `id`         bigint       NOT NULL AUTO_INCREMENT COMMENT '角色ID',
  `tenant_id`  bigint       NOT NULL COMMENT '租户ID',
  `code`       varchar(64)  NOT NULL COMMENT '角色编码',
  `name`       varchar(128) NOT NULL COMMENT '角色名称',
  `data_scope` tinyint      NOT NULL DEFAULT 1 COMMENT '数据范围：1本人 2本部门 3本部门及下级 4全部',
  `remark`     varchar(255) DEFAULT NULL COMMENT '备注',
  `status`     tinyint      NOT NULL DEFAULT 1 COMMENT '状态：1启用 0停用',
  `created_at` datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_code` (`tenant_id`, `code`)
) ENGINE=InnoDB COMMENT='角色';

DROP TABLE IF EXISTS `lc_user_role`;
CREATE TABLE `lc_user_role` (
  `user_id` bigint NOT NULL COMMENT '用户ID',
  `role_id` bigint NOT NULL COMMENT '角色ID',
  PRIMARY KEY (`user_id`, `role_id`),
  KEY `idx_ur_role` (`role_id`)
) ENGINE=InnoDB COMMENT='用户角色关联';

-- -------------------------------------------------------------
-- 菜单（同时承载目录、页面、按钮权限）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `lc_menu`;
CREATE TABLE `lc_menu` (
  `id`         bigint       NOT NULL COMMENT '菜单ID',
  `tenant_id`  bigint       NOT NULL COMMENT '租户ID',
  `parent_id`  bigint       NOT NULL DEFAULT 0 COMMENT '上级菜单，0为根',
  `code`       varchar(64)  NOT NULL COMMENT '菜单编码',
  `name`       varchar(64)  NOT NULL COMMENT '菜单名称',
  `type`       varchar(8)   NOT NULL DEFAULT 'PAGE' COMMENT '类型：DIR目录 PAGE页面 BTN按钮',
  `path`       varchar(255) DEFAULT NULL COMMENT '前端路由',
  `component`  varchar(255) DEFAULT NULL COMMENT '前端组件',
  `icon`       varchar(64)  DEFAULT NULL COMMENT '图标',
  `perm`       varchar(128) DEFAULT NULL COMMENT '权限标识，如 base:user:add',
  `sort`       int          NOT NULL DEFAULT 0 COMMENT '排序',
  `visible`    tinyint      NOT NULL DEFAULT 1 COMMENT '是否显示：1显示 0隐藏',
  `status`     tinyint      NOT NULL DEFAULT 1 COMMENT '状态：1启用 0停用',
  `created_at` datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_menu_code` (`tenant_id`, `code`),
  KEY `idx_menu_parent` (`tenant_id`, `parent_id`)
) ENGINE=InnoDB COMMENT='菜单与权限';

DROP TABLE IF EXISTS `lc_role_menu`;
CREATE TABLE `lc_role_menu` (
  `role_id` bigint NOT NULL COMMENT '角色ID',
  `menu_id` bigint NOT NULL COMMENT '菜单ID',
  PRIMARY KEY (`role_id`, `menu_id`),
  KEY `idx_rm_menu` (`menu_id`)
) ENGINE=InnoDB COMMENT='角色菜单关联';

-- -------------------------------------------------------------
-- 数据字典
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `lc_dict_type`;
CREATE TABLE `lc_dict_type` (
  `id`         bigint       NOT NULL AUTO_INCREMENT COMMENT '字典类型ID',
  `tenant_id`  bigint       NOT NULL COMMENT '租户ID',
  `code`       varchar(64)  NOT NULL COMMENT '类型编码',
  `name`       varchar(128) NOT NULL COMMENT '类型名称',
  `remark`     varchar(255) DEFAULT NULL COMMENT '备注',
  `status`     tinyint      NOT NULL DEFAULT 1 COMMENT '状态：1启用 0停用',
  `created_at` datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dict_type_code` (`tenant_id`, `code`)
) ENGINE=InnoDB COMMENT='字典类型';

DROP TABLE IF EXISTS `lc_dict_item`;
CREATE TABLE `lc_dict_item` (
  `id`         bigint       NOT NULL AUTO_INCREMENT COMMENT '字典项ID',
  `tenant_id`  bigint       NOT NULL COMMENT '租户ID',
  `type_code`  varchar(64)  NOT NULL COMMENT '所属类型编码',
  `label`      varchar(128) NOT NULL COMMENT '显示文本',
  `value`      varchar(128) NOT NULL COMMENT '存储值',
  `sort`       int          NOT NULL DEFAULT 0 COMMENT '排序',
  `status`     tinyint      NOT NULL DEFAULT 1 COMMENT '状态：1启用 0停用',
  `created_at` datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_dict_item_type` (`tenant_id`, `type_code`)
) ENGINE=InnoDB COMMENT='字典项';

-- -------------------------------------------------------------
-- 登录日志（M1 先落地表，便于审计）
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `lc_login_log`;
CREATE TABLE `lc_login_log` (
  `id`         bigint      NOT NULL AUTO_INCREMENT COMMENT '日志ID',
  `tenant_id`  bigint      DEFAULT NULL COMMENT '租户ID',
  `username`   varchar(64) NOT NULL COMMENT '登录账号',
  `success`    tinyint     NOT NULL COMMENT '结果：1成功 0失败',
  `message`    varchar(255) DEFAULT NULL COMMENT '失败原因',
  `ip`         varchar(64) DEFAULT NULL COMMENT '客户端IP',
  `user_agent` varchar(512) DEFAULT NULL COMMENT 'UA',
  `created_at` datetime    NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_login_log_user` (`username`, `created_at`)
) ENGINE=InnoDB COMMENT='登录日志';
