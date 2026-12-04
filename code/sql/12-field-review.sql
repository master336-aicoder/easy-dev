-- M2 第十二批：已发布字段锁定与变更评审
-- 幂等：重复执行安全

-- 1. 发布记录增加字段快照（发布时的字段结构，用于判断「已发布字段」）
SET @col := (SELECT COUNT(*) FROM information_schema.columns
             WHERE table_schema = DATABASE() AND table_name = 'lc_release' AND column_name = 'field_snapshot');
SET @ddl := IF(@col = 0,
  'ALTER TABLE lc_release ADD COLUMN field_snapshot TEXT NULL COMMENT ''发布时的字段结构快照 JSON''',
  'SELECT 1');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 2. 字段变更评审单
CREATE TABLE IF NOT EXISTS lc_field_review (
  id             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  tenant_id      BIGINT       NOT NULL COMMENT '租户',
  entity_id      BIGINT       NOT NULL COMMENT '实体',
  entity_code    VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '实体编码（冗余，便于查询）',
  field_code     VARCHAR(64)  NOT NULL COMMENT '字段编码',
  change_type    VARCHAR(16)  NOT NULL COMMENT 'MODIFY 改结构 / DROP 删除字段',
  before_json    TEXT         NULL COMMENT '变更前结构',
  after_json     TEXT         NULL COMMENT '变更后结构（DROP 时为空）',
  remark         VARCHAR(500) NULL COMMENT '申请说明',
  status         VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED/APPLIED',
  applicant_id   BIGINT       NULL COMMENT '申请人',
  applicant_name VARCHAR(64)  NULL COMMENT '申请人姓名',
  reviewer_id    BIGINT       NULL COMMENT '审批人',
  reviewer_name  VARCHAR(64)  NULL COMMENT '审批人姓名',
  reviewed_at    DATETIME     NULL COMMENT '审批时间',
  created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (id),
  KEY idx_entity (tenant_id, entity_id, status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '字段变更评审单';
