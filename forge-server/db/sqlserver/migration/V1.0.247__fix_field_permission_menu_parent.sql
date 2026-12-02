-- 补齐 SQL Server 的字段权限菜单及其按钮、API 资源。
DECLARE @field_platform bigint;
DECLARE @field_menu bigint;

SELECT TOP (1) @field_platform = id
FROM sys_resource
WHERE tenant_id = 1 AND resource_type = 1 AND del_flag = 0 AND client_code = N'pc'
  AND (resource_name IN (N'平台管理', N'系统管理') OR perms = N'system' OR path = N'/system')
ORDER BY CASE
    WHEN resource_name = N'平台管理' THEN 0
    WHEN resource_name = N'系统管理' THEN 1
    WHEN path = N'/system' THEN 2
    ELSE 3
END, id;

IF @field_platform IS NOT NULL
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM sys_resource
        WHERE tenant_id = 1 AND del_flag = 0 AND perms = N'system:fieldPermission:list'
    )
    BEGIN
        INSERT INTO sys_resource (
            tenant_id, resource_name, parent_id, resource_type, path, component, sort,
            is_external, open_target, is_public, menu_status, visible, perms, keep_alive, always_show,
            remark, create_by, create_time, update_by, update_time, create_dept, client_code, del_flag
        ) VALUES (
            1, N'字段权限', @field_platform, 2, N'/system/field-permission', N'system/field-permission/index', 86,
            0, N'_self', 0, 1, 1, N'system:fieldPermission:list', 0, 0,
            N'按角色设置页面字段权限', 1, SYSUTCDATETIME(), 1, SYSUTCDATETIME(), 1, N'pc', 0
        );
    END;

    UPDATE sys_resource
    SET parent_id = @field_platform, path = N'/system/field-permission', component = N'system/field-permission/index',
        visible = 1, menu_status = 1, update_by = 1, update_time = SYSUTCDATETIME()
    WHERE tenant_id = 1 AND del_flag = 0 AND perms = N'system:fieldPermission:list';

    SELECT TOP (1) @field_menu = id FROM sys_resource
    WHERE tenant_id = 1 AND del_flag = 0 AND perms = N'system:fieldPermission:list'
    ORDER BY id;

    INSERT INTO sys_resource (
        tenant_id, resource_name, parent_id, resource_type, sort,
        is_external, open_target, is_public, menu_status, visible, perms, api_method, api_url,
        keep_alive, always_show, create_by, create_time, update_by, update_time, create_dept, client_code, del_flag
    )
    SELECT 1, seed.resource_name, @field_menu, seed.resource_type, seed.sort,
           0, N'_self', 0, 1, 1, seed.perms, seed.api_method, seed.api_url,
           0, 0, 1, SYSUTCDATETIME(), 1, SYSUTCDATETIME(), 1, N'pc', 0
    FROM (VALUES
        (1, 3, N'字段权限查询', N'system:fieldPermission:query', NULL, NULL),
        (2, 3, N'字段权限新增', N'system:fieldPermission:add', NULL, NULL),
        (3, 3, N'字段权限修改', N'system:fieldPermission:edit', NULL, NULL),
        (4, 3, N'字段权限删除', N'system:fieldPermission:remove', NULL, NULL),
        (5, 4, N'字段权限列表 API', N'system:fieldPermission:api:list', N'GET', N'/system/fieldPermission/list'),
        (6, 4, N'字段权限详情 API', N'system:fieldPermission:api:detail', N'GET', N'/system/fieldPermission/*'),
        (7, 4, N'字段权限保存 API', N'system:fieldPermission:api:save', N'POST', N'/system/fieldPermission'),
        (8, 4, N'字段权限生效 API', N'system:fieldPermission:api:effective', N'GET', N'/system/fieldPermission/effective')
    ) seed(sort, resource_type, resource_name, perms, api_method, api_url)
    WHERE NOT EXISTS (
        SELECT 1 FROM sys_resource existing
        WHERE existing.tenant_id = 1 AND existing.del_flag = 0 AND existing.perms = seed.perms
    );

    INSERT INTO sys_role_resource (tenant_id, role_id, resource_id, create_time)
    SELECT DISTINCT existing.tenant_id, existing.role_id, @field_platform, SYSUTCDATETIME()
    FROM sys_role_resource existing
    WHERE existing.tenant_id = 1 AND existing.resource_id = @field_menu
      AND NOT EXISTS (
          SELECT 1 FROM sys_role_resource parent_grant
          WHERE parent_grant.tenant_id = existing.tenant_id
            AND parent_grant.role_id = existing.role_id
            AND parent_grant.resource_id = @field_platform
      );
END;
