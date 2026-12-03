-- 业务字典：客户等级（配合实体字段 level 的 dict_code）
INSERT INTO lc_dict_type (tenant_id, code, name, remark, status)
VALUES (1, 'customer_level', '客户等级', '客户档案的等级枚举', 1)
ON DUPLICATE KEY UPDATE name = VALUES(name);

INSERT INTO lc_dict_item (tenant_id, type_code, label, value, sort, status)
VALUES
  (1, 'customer_level', '战略客户', 'S', 1, 1),
  (1, 'customer_level', 'A 类客户', 'A', 2, 1),
  (1, 'customer_level', 'B 类客户', 'B', 3, 1),
  (1, 'customer_level', 'C 类客户', 'C', 4, 1)
ON DUPLICATE KEY UPDATE label = VALUES(label), sort = VALUES(sort);