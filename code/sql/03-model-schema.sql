-- =============================================================
-- 低代码平台 数据库结构 v2（M2 建模域元数据）
-- 数据库：MySQL 8.0+，字符集 utf8mb4
-- 约定与 01-schema.sql 一致：bigint 主键、tenant_id 行级隔离、时间由库维护
-- =============================================================

-- -------------------------------------------------------------
-- 应用：建模的最高组织单元，一个应用内可建模块、实体、表单、流程
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `lc_app`;
CREATE TABLE `lc_app` (
  `id`         bigint       NOT NULL AUTO_INCREMENT COMMENT '应用ID',
  `tenant_id`  bigint       NOT NULL COMMENT '租户ID',
  `code`       varchar(50)  NOT NULL COMMENT '应用编码，^[a-z][a-z0-9_]{1,40}$',
  `name`       varchar(100) NOT NULL COMMENT '应用名称',
  `icon`       varchar(64)  DEFAULT NULL COMMENT '图标名',
  `remark`     varchar(255) DEFAULT NULL COMMENT '说明',
  `sort`       int          NOT NULL DEFAULT 0 COMMENT '排序',
  `status`     tinyint      NOT NULL DEFAULT 1 COMMENT '状态：1启用 0停用',
  `deleted`    tinyint      NOT NULL DEFAULT 0 COMMENT '逻辑删除：1已删除',
  `version`    int          NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
  `created_by` bigint       DEFAULT NULL COMMENT '创建人',
  `created_at` datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_by` bigint       DEFAULT NULL COMMENT '更新人',
  `updated_at` datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_app_code` (`tenant_id`, `code`),
  KEY `idx_app_status` (`tenant_id`, `status`, `sort`)
) ENGINE=InnoDB COMMENT='应用';

-- -------------------------------------------------------------
-- 模块：应用内的分组，可多级，挂菜单与页面
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `lc_module`;
CREATE TABLE `lc_module` (
  `id`         bigint       NOT NULL AUTO_INCREMENT COMMENT '模块ID',
  `tenant_id`  bigint       NOT NULL COMMENT '租户ID',
  `app_id`     bigint       NOT NULL COMMENT '所属应用',
  `parent_id`  bigint       NOT NULL DEFAULT 0 COMMENT '上级模块，0为根',
  `code`       varchar(50)  NOT NULL COMMENT '模块编码',
  `name`       varchar(100) NOT NULL COMMENT '模块名称',
  `icon`       varchar(64)  DEFAULT NULL COMMENT '图标名',
  `sort`       int          NOT NULL DEFAULT 0 COMMENT '排序',
  `status`     tinyint      NOT NULL DEFAULT 1 COMMENT '状态：1启用 0停用',
  `deleted`    tinyint      NOT NULL DEFAULT 0 COMMENT '逻辑删除：1已删除',
  `created_by` bigint       DEFAULT NULL,
  `created_at` datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_by` bigint       DEFAULT NULL,
  `updated_at` datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_module_code` (`tenant_id`, `app_id`, `code`),
  KEY `idx_module_parent` (`app_id`, `parent_id`, `sort`)
) ENGINE=InnoDB COMMENT='模块';

-- -------------------------------------------------------------
-- 实体：对应一张业务表 biz_{appCode}_{entityCode}
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `lc_entity`;
CREATE TABLE `lc_entity` (
  `id`          bigint       NOT NULL AUTO_INCREMENT COMMENT '实体ID',
  `tenant_id`   bigint       NOT NULL COMMENT '租户ID',
  `app_id`      bigint       NOT NULL COMMENT '所属应用',
  `module_id`   bigint       NOT NULL DEFAULT 0 COMMENT '所属模块，0为未归类',
  `code`        varchar(50)  NOT NULL COMMENT '实体编码，^[a-z][a-z0-9_]{1,40}$',
  `name`        varchar(100) NOT NULL COMMENT '实体名称',
  `table_name`  varchar(80)  NOT NULL COMMENT '物理表名 biz_{appCode}_{entityCode}',
  `pk_strategy` varchar(20)  NOT NULL DEFAULT 'AUTO' COMMENT '主键策略：AUTO自增 SNOWFLAKE雪花 UUID',
  `remark`      varchar(255) DEFAULT NULL COMMENT '说明',
  `status`      tinyint      NOT NULL DEFAULT 1 COMMENT '状态：1启用 0停用',
  `deleted`     tinyint      NOT NULL DEFAULT 0 COMMENT '逻辑删除：1已删除',
  `version`     int          NOT NULL DEFAULT 0 COMMENT '元数据版本，发布时递增',
  `created_by`  bigint       DEFAULT NULL,
  `created_at`  datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_by`  bigint       DEFAULT NULL,
  `updated_at`  datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_entity_code` (`tenant_id`, `app_id`, `code`),
  UNIQUE KEY `uk_entity_table` (`tenant_id`, `table_name`),
  KEY `idx_entity_module` (`app_id`, `module_id`)
) ENGINE=InnoDB COMMENT='实体（元数据）';

-- -------------------------------------------------------------
-- 字段：实体的列定义，是 DDL 生成器的输入
-- -------------------------------------------------------------
DROP TABLE IF EXISTS `lc_field`;
CREATE TABLE `lc_field` (
  `id`            bigint       NOT NULL AUTO_INCREMENT COMMENT '字段ID',
  `tenant_id`     bigint       NOT NULL COMMENT '租户ID',
  `entity_id`     bigint       NOT NULL COMMENT '所属实体',
  `code`          varchar(50)  NOT NULL COMMENT '字段编码，^[a-z][a-z0-9_]{1,40}$',
  `column_name`   varchar(50)  NOT NULL COMMENT '物理列名',
  `name`          varchar(100) NOT NULL COMMENT '字段名称',
  `data_type`     varchar(20)  NOT NULL COMMENT '类型：STRING TEXT INT BIGINT DECIMAL BOOL DATE DATETIME DICT REF ENUM',
  `length`        int          DEFAULT NULL COMMENT '长度（STRING/DECIMAL）',
  `scale`         int          DEFAULT NULL COMMENT '小数位（DECIMAL）',
  `required`      tinyint      NOT NULL DEFAULT 0 COMMENT '必填',
  `unique_flag`   tinyint      NOT NULL DEFAULT 0 COMMENT '唯一',
  `default_value` varchar(255) DEFAULT NULL COMMENT '默认值',
  `dict_code`     varchar(50)  DEFAULT NULL COMMENT '字典编码（data_type=DICT）',
  `ref_entity_id` bigint       DEFAULT NULL COMMENT '引用实体（data_type=REF）',
  `sort`          int          NOT NULL DEFAULT 0 COMMENT '排序',
  `ext_json`      json         DEFAULT NULL COMMENT '扩展属性（校验规则、组件配置）',
  `status`        tinyint      NOT NULL DEFAULT 1 COMMENT '状态：1启用 0停用',
  `created_at`    datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at`    datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_field_code` (`entity_id`, `code`),
  KEY `idx_field_sort` (`entity_id`, `sort`)
) ENGINE=InnoDB COMMENT='实体字段';
