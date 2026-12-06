INSERT INTO sys_role_resource (tenant_id, role_id, resource_id)
SELECT 1, 11, id FROM sys_resource
WHERE tenant_id = 1 AND del_flag = 0 AND perms IN ('employee:export', 'employee:api:export');
