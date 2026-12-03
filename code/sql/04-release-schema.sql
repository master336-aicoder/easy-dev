-- 04-release-schema.sql  M2 第四批：实体发布记录
-- 每次发布生成一条记录，保存当时的 DDL 与变更类型，供追溯使用。

USE `lc_platform`;

CREATE TABLE IF NOT EXISTS `lc_release` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `tenant_id`   BIGINT       NOT NULL,
  `app_id`      BIGINT       NOT NULL,
  `entity_id`   BIGINT       NOT NULL,
  `version`     INT          NOT NULL,
  `table_name`  VARCHAR(64)  NOT NULL,
  `change_type` VARCHAR(16)  NOT NULL COMMENT 'CREATE / ALTER / NONE',
  `ddl_text`    TEXT         NULL,
  `status`      TINYINT      NOT NULL DEFAULT 1,
  `created_by`  BIGINT       NULL,
  `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_release_entity` (`tenant_id`, `entity_id`, `version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='实体发布记录';
