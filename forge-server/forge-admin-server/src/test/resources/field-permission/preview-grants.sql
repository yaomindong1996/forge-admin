INSERT INTO sys_role_resource (tenant_id, role_id, resource_id)
SELECT 1, 11, id FROM sys_resource
WHERE tenant_id = 1 AND del_flag = 0 AND perms IN ('employee:export', 'employee:api:export');

UPDATE sys_data_scope_config SET region_code_column = 'region_code'
WHERE tenant_id = 1 AND resource_code = 'employee';

INSERT INTO sys_resource (id, tenant_id, parent_id, resource_name, resource_type, perms, client_code, api_method, api_url)
VALUES (416, 1, 412, '读角色数据范围', 4, 'system:role:api:dataScopes:query', 'pc', 'GET', '/system/role/*/dataScopes'),
       (417, 1, 412, '写角色数据范围', 4, 'system:role:api:dataScopes:save', 'pc', 'POST', '/system/role/*/dataScopes');
INSERT INTO sys_role_resource (tenant_id, role_id, resource_id)
VALUES (1, 15, 416), (1, 15, 417);

CREATE TABLE sys_user_role (tenant_id BIGINT, user_id BIGINT, role_id BIGINT);

INSERT INTO sys_role (id, tenant_id, role_name, role_key, org_scope_type, data_scope, role_status)
VALUES (16, 1, '本人经办', 'personal-records', 1, 5, 1),
       (17, 1, '区划业务', 'regional-records', 1, 7, 1);
INSERT INTO sys_user_org_role (tenant_id, user_id, org_id, role_id)
VALUES (1, 24, 73, 16), (1, 24, 73, 17);
