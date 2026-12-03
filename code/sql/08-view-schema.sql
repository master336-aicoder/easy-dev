-- 07 视图配置表：列表视图、表单视图的列显隐、宽度、默认排序与分页
-- 执行：mysql -uroot -proot lc_platform < 08-view-schema.sql

CREATE TABLE IF NOT EXISTS lc_view (
    id           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    tenant_id    BIGINT       NOT NULL DEFAULT 1 COMMENT '租户',
    app_id       BIGINT       NOT NULL COMMENT '所属应用',
    entity_id    BIGINT       NOT NULL COMMENT '所属实体',
    code         VARCHAR(64)  NOT NULL COMMENT '视图编码',
    name         VARCHAR(100) NOT NULL COMMENT '视图名称',
    type         VARCHAR(16)  NOT NULL DEFAULT 'LIST' COMMENT '视图类型：LIST',
    config_json  JSON         NULL COMMENT '视图配置：columns/sort/pageSize/filters',
    is_default   TINYINT      NOT NULL DEFAULT 0 COMMENT '是否实体默认视图',
    status       TINYINT      NOT NULL DEFAULT 1 COMMENT '1 启用 0 停用',
    deleted      TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
    version      INT          NOT NULL DEFAULT 1 COMMENT '乐观锁版本',
    created_by   BIGINT       NULL COMMENT '创建人',
    created_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    updated_by   BIGINT       NULL COMMENT '更新人',
    updated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    UNIQUE KEY uk_view_code (tenant_id, entity_id, code),
    KEY idx_view_entity (tenant_id, entity_id, status, deleted)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT ='低代码视图配置';

-- 菜单：应用设计 → 视图设计
INSERT INTO lc_menu (id, tenant_id, parent_id, code, name, type, path, icon, sort, visible, status)
VALUES (107, 1, 1, 'design:view', '视图设计', 'PAGE', '/design/view', 'Tickets', 7, 1, 1)
ON DUPLICATE KEY UPDATE name = VALUES(name), path = VALUES(path), sort = VALUES(sort), status = 1;

INSERT INTO lc_role_menu (role_id, menu_id)
SELECT r.id, 107 FROM lc_role r WHERE r.code = 'ADMIN' AND r.tenant_id = 1
  AND NOT EXISTS (SELECT 1 FROM lc_role_menu rm WHERE rm.role_id = r.id AND rm.menu_id = 107);
