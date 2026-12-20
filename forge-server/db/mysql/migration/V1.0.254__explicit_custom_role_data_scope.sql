-- 历史关联仍保留原有数据集范围。管理员保存组织选择时启用组织过滤。
ALTER TABLE sys_role_data_scope ADD COLUMN explicit_selection TINYINT NOT NULL DEFAULT 0 COMMENT '已确认用于数据集行权限';

-- 只归一曾经通过同租户关联解析为自定义组织的配置。
UPDATE sys_role
SET data_scope = 8
WHERE data_scope = 5
  AND del_flag = 0
  AND EXISTS (
      SELECT 1 FROM sys_role_data_scope org_scope
      WHERE org_scope.tenant_id = sys_role.tenant_id AND org_scope.role_id = sys_role.id
  );

UPDATE sys_role_module_data_scope
SET data_scope = 8
WHERE data_scope = 5
  AND EXISTS (
      SELECT 1 FROM sys_role_data_scope org_scope
      INNER JOIN sys_role role_def
          ON role_def.tenant_id = org_scope.tenant_id AND role_def.id = org_scope.role_id
         AND role_def.del_flag = 0
      WHERE org_scope.tenant_id = sys_role_module_data_scope.tenant_id
        AND org_scope.role_id = sys_role_module_data_scope.role_id
  );

INSERT INTO sys_dict_data (
    tenant_id, dict_sort, dict_label, dict_value, dict_type, list_class, is_default,
    dict_status, remark, create_by, create_time, update_by, update_time, create_dept
)
SELECT 1, 8, '自定义组织', '8', 'sys_role_data_scope', 'info', 'N',
       1, '查看指定组织的记录', 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP, 1
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data
    WHERE tenant_id = 1 AND dict_type = 'sys_role_data_scope' AND dict_value = '8' AND del_flag = 0
);
