-- M2 第十五批：运行时数据权限（字段级读写 + 行级范围）
-- 幂等：重复执行安全

CREATE TABLE IF NOT EXISTS lc_data_perm (
  id           BIGINT       NOT NULL COMMENT '主键',
  tenant_id    BIGINT       NOT NULL COMMENT '租户',
  entity_id    BIGINT       NOT NULL COMMENT '实体',
  role_id      BIGINT       NOT NULL COMMENT '角色',
  read_fields  TEXT         NULL COMMENT '可读字段编码，逗号分隔；NULL 表示全部',
  write_fields TEXT         NULL COMMENT '可写字段编码，逗号分隔；NULL 表示全部',
  row_scope    VARCHAR(20)  NOT NULL DEFAULT 'ALL' COMMENT '行级范围：ALL 全部 / SELF 仅本人创建',
  status       TINYINT      NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_data_perm (tenant_id, entity_id, role_id),
  KEY idx_data_perm_entity (tenant_id, entity_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '运行时数据权限';
