-- 角色授权工作台使用已保存的权限；员工列表、详情和导出共用此查询范围。
INSERT INTO sys_data_scope_config (
    tenant_id, resource_code, resource_name, mapper_method, table_alias,
    user_id_column, org_id_column, tenant_id_column, enabled, remark, del_flag
)
SELECT 1, 'employee', N'员工管理', 'com.mdframe.forge.employee.mapper.EmployeeMapper.selectScoped',
       'e', 'create_by', 'dept_id', 'tenant_id', 1, N'员工列表、详情和导出', 0
WHERE NOT EXISTS (
    SELECT 1 FROM sys_data_scope_config
    WHERE tenant_id = 1 AND del_flag = 0
      AND mapper_method = 'com.mdframe.forge.employee.mapper.EmployeeMapper.selectScoped'
);

-- 预览接口跟随既有角色编辑授权，后台另行校验管理员身份与当前租户。
INSERT INTO sys_resource (
    tenant_id, resource_name, parent_id, resource_type, sort, is_public,
    menu_status, visible, perms, api_method, api_url, client_code, min_user_type, del_flag
)
SELECT 1, entry.resource_name, parent.id, 4, entry.sort, 0,
       1, 1, entry.perms, 'GET', entry.api_url, 'pc', 1, 0
FROM (
    SELECT 20 AS sort, N'查询可预览角色成员' AS resource_name,
           'system:role:api:permission-preview-subjects' AS perms,
           '/system/role/*/permission-preview/subjects' AS api_url
    UNION ALL
    SELECT 21, N'查询角色生效权限', 'system:role:api:permission-preview', '/system/role/*/permission-preview'
) entry
CROSS JOIN (
    SELECT MIN(id) AS id FROM sys_resource
    WHERE tenant_id = 1 AND del_flag = 0 AND resource_type = 2 AND perms = 'system:role:list'
) parent
WHERE parent.id IS NOT NULL AND NOT EXISTS (
    SELECT 1 FROM sys_resource existing
    WHERE existing.tenant_id = 1 AND existing.resource_type = 4 AND existing.client_code = 'pc'
      AND existing.perms = entry.perms AND existing.del_flag = 0
);

INSERT INTO sys_role_resource (tenant_id, role_id, resource_id, create_time)
SELECT DISTINCT grant_source.tenant_id, grant_source.role_id, target.id, CURRENT_TIMESTAMP
FROM sys_role_resource grant_source
JOIN sys_resource source ON source.id = grant_source.resource_id
    AND source.tenant_id = 1 AND source.perms = 'system:role:edit' AND source.del_flag = 0
JOIN sys_resource target ON target.tenant_id = 1 AND target.del_flag = 0 AND target.client_code = 'pc'
    AND target.resource_type = 4
    AND target.perms IN ('system:role:api:permission-preview-subjects', 'system:role:api:permission-preview')
WHERE NOT EXISTS (
    SELECT 1 FROM sys_role_resource existing
    WHERE existing.tenant_id = grant_source.tenant_id AND existing.role_id = grant_source.role_id
      AND existing.resource_id = target.id
);

-- 已挂载原生员工管理页面时，在该页面下登记导出按钮和独立 API。
INSERT INTO sys_resource (
    tenant_id, resource_name, parent_id, resource_type, sort, is_public,
    menu_status, visible, perms, api_method, api_url, client_code, del_flag
)
SELECT 1, entry.resource_name, parent.id, entry.resource_type, entry.sort, 0,
       1, 1, entry.perms, entry.api_method, entry.api_url, 'pc', 0
FROM (
    SELECT 24 AS sort, N'导出员工' AS resource_name, 3 AS resource_type, 'employee:export' AS perms,
           CAST(NULL AS varchar(16)) AS api_method, CAST(NULL AS varchar(128)) AS api_url
    UNION ALL
    SELECT 25, N'导出员工API', 4, 'employee:api:export', 'POST', '/employee/export'
) entry
CROSS JOIN (
    SELECT MIN(id) AS id FROM sys_resource
    WHERE tenant_id = 1 AND del_flag = 0 AND resource_type = 2
      AND (client_code = 'pc' OR client_code IS NULL OR client_code = '')
      AND component IN ('employee/index', '/employee/index', 'employee/index.vue',
                        'views/employee/index', 'views/employee/index.vue', '/src/views/employee/index.vue')
) parent
WHERE parent.id IS NOT NULL AND NOT EXISTS (
    SELECT 1 FROM sys_resource existing
    WHERE existing.tenant_id = 1 AND existing.resource_type = entry.resource_type
      AND existing.client_code = 'pc' AND existing.perms = entry.perms AND existing.del_flag = 0
);
