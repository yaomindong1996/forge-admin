-- 新租户初始化曾将内置租户管理员的范围误设为全部数据（1）。恢复为本租户数据（2）。
UPDATE sys_role
SET data_scope = 2
WHERE tenant_id > 1
  AND role_key = 'tenant_admin'
  AND is_system = 1
  AND del_flag = 0
  AND data_scope = 1;
