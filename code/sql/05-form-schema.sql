-- M2 表单设计：lc_form
-- 一张表单 = 一个实体在某种模式下的 FormSchema（06 第 6.1 节协议）

CREATE TABLE IF NOT EXISTS `lc_form` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `tenant_id`   BIGINT       NOT NULL COMMENT '租户',
  `app_id`      BIGINT       NOT NULL COMMENT '所属应用',
  `entity_id`   BIGINT       NOT NULL COMMENT '所属实体',
  `code`        VARCHAR(64)  NOT NULL COMMENT '表单编码',
  `name`        VARCHAR(128) NOT NULL COMMENT '表单名称',
  `mode`        VARCHAR(16)  NOT NULL DEFAULT 'CREATE' COMMENT '模式：CREATE/EDIT/VIEW',
  `schema_json` LONGTEXT     NULL COMMENT 'FormSchema JSON',
  `status`      TINYINT      NOT NULL DEFAULT 1 COMMENT '1 启用 0 停用',
  `deleted`     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `version`     INT          NOT NULL DEFAULT 1 COMMENT '版本号',
  `created_by`  BIGINT       NULL COMMENT '创建人',
  `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_by`  BIGINT       NULL COMMENT '更新人',
  `updated_at`  DATETIME     NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_form_code` (`tenant_id`, `entity_id`, `code`),
  KEY `idx_form_entity` (`tenant_id`, `entity_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='表单元数据';
