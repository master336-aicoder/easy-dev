-- ---------------------------------------------------------------
-- M2 第八批：页面配置 lc_page
-- 页面 = 实体 + 视图/表单 的可路由组合，一个页面就是菜单里的一项
-- ---------------------------------------------------------------

CREATE TABLE IF NOT EXISTS lc_page (
  id          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  tenant_id   BIGINT       NOT NULL DEFAULT 1 COMMENT '租户',
  app_id      BIGINT       NOT NULL COMMENT '所属应用',
  entity_id   BIGINT       NOT NULL COMMENT '绑定实体',
  code        VARCHAR(64)  NOT NULL COMMENT '页面编码',
  name        VARCHAR(100) NOT NULL COMMENT '页面名称',
  type        VARCHAR(16)  NOT NULL DEFAULT 'LIST' COMMENT 'LIST 列表页 / FORM 表单页',
  view_id     BIGINT       NULL COMMENT 'LIST 页绑定的视图',
  form_id     BIGINT       NULL COMMENT 'FORM 页（或 LIST 页新建/编辑）绑定的表单',
  config_json JSON         NOT NULL COMMENT '页面布局与行为配置',
  remark      VARCHAR(255) NULL COMMENT '备注',
  status      TINYINT      NOT NULL DEFAULT 1 COMMENT '1 启用 0 停用',
  deleted     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  version     INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
  created_by  BIGINT       NULL,
  created_at  DATETIME     NULL,
  updated_by  BIGINT       NULL,
  updated_at  DATETIME     NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_page_code (tenant_id, app_id, code),
  KEY idx_page_entity (tenant_id, entity_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT '页面配置';

-- 菜单「页面设计」已由 02-init-data.sql 建好（id=104）；缺失时兜底插入，保证授权可用
INSERT INTO lc_menu (id, parent_id, type, code, name, path, icon, perm, sort, visible, status)
SELECT 104, 100, 'PAGE', 'design:page', '页面设计', '/design/page', 'Document', 'design:page', 4, 1, 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM lc_menu WHERE id = 104);

-- 给 ADMIN 补齐页面设计菜单授权（幂等）
INSERT INTO lc_role_menu (role_id, menu_id)
SELECT r.id, 104 FROM lc_role r
WHERE r.code = 'ADMIN'
  AND NOT EXISTS (SELECT 1 FROM lc_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = 104);
