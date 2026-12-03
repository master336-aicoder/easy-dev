-- =============================================================
-- 低代码平台 初始化数据 v1（M1 底座）
-- 依赖：01-schema.sql 已执行
-- 账号：admin / Admin@123（超管）、zhangsan / User@123（普通）、lisi / User@123（部门经理）
-- 说明：密码列为 PBKDF2-HMAC-SHA256 散列（迭代 12 万次、16 字节盐），不存明文。
-- =============================================================

USE `lc_platform`;

DELETE FROM `lc_user_role`;
DELETE FROM `lc_role_menu`;
DELETE FROM `lc_dict_item`;
DELETE FROM `lc_dict_type`;
DELETE FROM `lc_menu`;
DELETE FROM `lc_role`;
DELETE FROM `lc_user`;
DELETE FROM `lc_dept`;
DELETE FROM `lc_tenant`;

-- 租户 ---------------------------------------------------------
INSERT INTO `lc_tenant` (`id`, `code`, `name`, `status`) VALUES
  (1, 'default', '默认租户', 1);

-- 组织 ---------------------------------------------------------
INSERT INTO `lc_dept` (`id`, `tenant_id`, `parent_id`, `code`, `name`, `leader`, `sort`) VALUES
  (100, 1, 0,   'HQ',    '总部',     '系统管理员', 1),
  (110, 1, 100, 'RD',    '研发中心', '张三',       1),
  (120, 1, 100, 'FIN',   '财务部',   '李四',       2),
  (130, 1, 100, 'MKT',   '市场部',   NULL,         3);

-- 角色 ---------------------------------------------------------
INSERT INTO `lc_role` (`id`, `tenant_id`, `code`, `name`, `data_scope`, `remark`) VALUES
  (1, 1, 'ADMIN',   '超级管理员', 4, '拥有全部菜单与全部数据'),
  (2, 1, 'USER',    '普通用户',   1, '仅业务办理与看板，数据范围本人'),
  (3, 1, 'MANAGER', '部门经理',   3, '业务办理与看板，数据范围本部门及下级');

-- 用户 ---------------------------------------------------------
INSERT INTO `lc_user` (`id`, `tenant_id`, `dept_id`, `username`, `password_hash`, `display_name`, `mobile`, `email`) VALUES
  (1001, 1, 100, 'admin',
   'pbkdf2$120000$pQ3NP9FsllnRkONjhbJaZw==$iHBT68gCD1uMjKJAPdkCD7rjYBlvmWKmRw72ubPsPaA=',
   '系统管理员', '13800000001', 'admin@lc.local'),
  (1002, 1, 110, 'zhangsan',
   'pbkdf2$120000$LUHSMMaiK3/K7sybPC8Bkg==$v+pSQqn3NsnhRo0NSk4Tgs5VJVLOpy/HF/SMM7Wzha8=',
   '张三', '13800000002', 'zhangsan@lc.local'),
  (1003, 1, 120, 'lisi',
   'pbkdf2$120000$LUHSMMaiK3/K7sybPC8Bkg==$v+pSQqn3NsnhRo0NSk4Tgs5VJVLOpy/HF/SMM7Wzha8=',
   '李四', '13800000003', 'lisi@lc.local');

INSERT INTO `lc_user_role` (`user_id`, `role_id`) VALUES
  (1001, 1),
  (1002, 2),
  (1003, 3);

-- 菜单 ---------------------------------------------------------
INSERT INTO `lc_menu` (`id`, `tenant_id`, `parent_id`, `code`, `name`, `type`, `path`, `component`, `icon`, `perm`, `sort`) VALUES
  (1,   1, 0, 'design',        '应用设计', 'DIR',  '/design',      NULL, 'Grid',           NULL, 1),
  (101, 1, 1, 'design:app',    '应用管理', 'PAGE', '/design/app',    'design/app',    'Files',          'design:app:view',    1),
  (102, 1, 1, 'design:entity', '数据建模', 'PAGE', '/design/entity', 'design/entity', 'Coin',           'design:entity:view', 2),
  (103, 1, 1, 'design:form',   '表单设计', 'PAGE', '/design/form',   'design/form',   'EditPen',        'design:form:view',   3),
  (104, 1, 1, 'design:page',   '页面设计', 'PAGE', '/design/page',   'design/page',   'Document',       'design:page:view',   4),
  (105, 1, 1, 'design:flow',   '流程设计', 'PAGE', '/design/flow',   'design/flow',   'Share',          'design:flow:view',   5),

  (2,   1, 0, 'run',           '业务办理', 'DIR',  '/run',         NULL, 'List',           NULL, 2),
  (201, 1, 2, 'run:todo',      '我的待办', 'PAGE', '/run/todo',      'run/todo',      'Bell',           'run:todo:view',      1),
  (202, 1, 2, 'run:done',      '我的已办', 'PAGE', '/run/done',      'run/done',      'Finished',       'run:done:view',      2),
  (203, 1, 2, 'run:start',     '发起流程', 'PAGE', '/run/start',     'run/start',     'Promotion',      'run:start:view',     3),
  (204, 1, 2, 'run:cc',        '抄送我的', 'PAGE', '/run/cc',        'run/cc',        'CopyDocument',   'run:cc:view',        4),

  (3,   1, 0, 'report',        '数据分析', 'DIR',  '/report',      NULL, 'DataAnalysis',   NULL, 3),
  (301, 1, 3, 'report:board',  '我的看板', 'PAGE', '/report/board',  'report/board',  'PieChart',       'report:board:view',  1),

  (4,   1, 0, 'admin',         '系统管理', 'DIR',  '/admin',       NULL, 'Setting',        NULL, 4),
  (401, 1, 4, 'admin:org',     '组织架构', 'PAGE', '/admin/org',     'admin/org',     'OfficeBuilding', 'admin:org:view',     1),
  (402, 1, 4, 'admin:user',    '用户管理', 'PAGE', '/admin/user',    'admin/user',    'User',           'admin:user:view',    2),
  (403, 1, 4, 'admin:role',    '角色权限', 'PAGE', '/admin/role',    'admin/role',    'Lock',           'admin:role:view',    3),
  (404, 1, 4, 'admin:dict',    '数据字典', 'PAGE', '/admin/dict',    'admin/dict',    'Collection',     'admin:dict:view',    4),
  (405, 1, 4, 'admin:log',     '操作日志', 'PAGE', '/admin/log',     'admin/log',     'Tickets',        'admin:log:view',     5);

-- 按钮权限（仅示例，后续随功能补齐）
INSERT INTO `lc_menu` (`id`, `tenant_id`, `parent_id`, `code`, `name`, `type`, `perm`, `sort`) VALUES
  (402001, 1, 402, 'admin:user:add',    '新增用户', 'BTN', 'admin:user:add',    1),
  (402002, 1, 402, 'admin:user:edit',   '编辑用户', 'BTN', 'admin:user:edit',   2),
  (402003, 1, 402, 'admin:user:reset',  '重置密码', 'BTN', 'admin:user:reset',  3),
  (403001, 1, 403, 'admin:role:assign', '分配权限', 'BTN', 'admin:role:assign', 1);

-- 角色菜单：ADMIN 全量（含按钮） -------------------------------
INSERT INTO `lc_role_menu` (`role_id`, `menu_id`)
SELECT 1, `id` FROM `lc_menu`;

-- 角色菜单：USER 仅业务办理 + 数据分析 -------------------------
INSERT INTO `lc_role_menu` (`role_id`, `menu_id`) VALUES
  (2, 2), (2, 201), (2, 202), (2, 203), (2, 204),
  (2, 3), (2, 301);

-- 角色菜单：MANAGER 业务办理 + 数据分析 + 组织只读 ------------
INSERT INTO `lc_role_menu` (`role_id`, `menu_id`) VALUES
  (3, 2), (3, 201), (3, 202), (3, 203), (3, 204),
  (3, 3), (3, 301),
  (3, 4), (3, 401);

-- 字典 ---------------------------------------------------------
INSERT INTO `lc_dict_type` (`id`, `tenant_id`, `code`, `name`, `remark`) VALUES
  (1, 1, 'sys_status',   '通用状态',   '启用/停用'),
  (2, 1, 'data_scope',   '数据范围',   '角色可见数据范围'),
  (3, 1, 'menu_type',    '菜单类型',   '目录/页面/按钮');

INSERT INTO `lc_dict_item` (`id`, `tenant_id`, `type_code`, `label`, `value`, `sort`) VALUES
  (1, 1, 'sys_status', '启用', '1', 1),
  (2, 1, 'sys_status', '停用', '0', 2),
  (3, 1, 'data_scope', '本人',         '1', 1),
  (4, 1, 'data_scope', '本部门',       '2', 2),
  (5, 1, 'data_scope', '本部门及下级', '3', 3),
  (6, 1, 'data_scope', '全部',         '4', 4),
  (7, 1, 'menu_type',  '目录', 'DIR',  1),
  (8, 1, 'menu_type',  '页面', 'PAGE', 2),
  (9, 1, 'menu_type',  '按钮', 'BTN',  3);
