-- 修复：字段权限菜单挂到「平台管理」；若 V1.0.246 因父菜单匹配失败未插入则补建

WITH platform AS (
  SELECT id
  FROM sys_resource
  WHERE tenant_id = 1 AND resource_type = 1 AND del_flag = 0 AND client_code = 'pc'
    AND (
      resource_name = '平台管理'
      OR resource_name = '系统管理'
      OR perms = 'system'
      OR path = '/system'
    )
  ORDER BY CASE
    WHEN resource_name = '平台管理' THEN 0
    WHEN resource_name = '系统管理' THEN 1
    WHEN path = '/system' THEN 2
    ELSE 3
  END, id
  LIMIT 1
)
INSERT INTO sys_resource (
  tenant_id, resource_name, parent_id, resource_type, path, component, sort,
  is_external, open_target, is_public, menu_status, visible, perms,
  api_method, api_url, keep_alive, always_show, remark,
  create_by, create_time, update_by, update_time, create_dept, client_code, del_flag
)
SELECT 1, '字段权限', platform.id, 2, '/system/field-permission', 'system/field-permission/index', 86,
       0, '_self', 0, 1, 1, 'system:fieldPermission:list',
       NULL, NULL, 0, 0, '通用字段级权限配置',
       1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP, 1, 'pc', 0
FROM platform
WHERE NOT EXISTS (
  SELECT 1 FROM sys_resource
  WHERE tenant_id = 1 AND del_flag = 0 AND perms = 'system:fieldPermission:list'
);

UPDATE sys_resource menu
SET parent_id = platform.id,
    path = '/system/field-permission',
    component = 'system/field-permission/index',
    visible = 1,
    menu_status = 1,
    update_by = 1,
    update_time = CURRENT_TIMESTAMP
FROM (
  SELECT id
  FROM sys_resource
  WHERE tenant_id = 1 AND resource_type = 1 AND del_flag = 0 AND client_code = 'pc'
    AND (
      resource_name = '平台管理'
      OR resource_name = '系统管理'
      OR perms = 'system'
      OR path = '/system'
    )
  ORDER BY CASE
    WHEN resource_name = '平台管理' THEN 0
    WHEN resource_name = '系统管理' THEN 1
    WHEN path = '/system' THEN 2
    ELSE 3
  END, id
  LIMIT 1
) platform
WHERE menu.tenant_id = 1
  AND menu.del_flag = 0
  AND menu.perms = 'system:fieldPermission:list'
  AND platform.id IS NOT NULL;

INSERT INTO sys_resource (
  tenant_id, resource_name, parent_id, resource_type, sort,
  is_external, open_target, is_public, menu_status, visible, perms,
  api_method, api_url, keep_alive, always_show, remark,
  create_by, create_time, update_by, update_time, create_dept, client_code, del_flag
)
SELECT 1, seed.resource_name, parent.id, seed.resource_type, seed.sort,
       0, '_self', 0, 1, 1, seed.perms,
       seed.api_method, seed.api_url, 0, 0, seed.remark,
       1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP, 1, 'pc', 0
FROM (
  SELECT 1 AS sort, 3 AS resource_type, '字段权限查询' AS resource_name, 'system:fieldPermission:query' AS perms,
         NULL::varchar AS api_method, NULL::varchar AS api_url, '查询字段权限配置' AS remark
  UNION ALL SELECT 2, 3, '字段权限新增', 'system:fieldPermission:add', NULL, NULL, '新增字段策略'
  UNION ALL SELECT 3, 3, '字段权限修改', 'system:fieldPermission:edit', NULL, NULL, '修改字段策略与角色授权'
  UNION ALL SELECT 4, 3, '字段权限删除', 'system:fieldPermission:remove', NULL, NULL, '删除字段策略'
  UNION ALL SELECT 5, 4, '字段权限列表API', 'system:fieldPermission:api:list',
         'GET', '/system/fieldPermission/list', '分页/按对象查询策略'
  UNION ALL SELECT 6, 4, '字段权限详情API', 'system:fieldPermission:api:detail',
         'GET', '/system/fieldPermission/*', '查询对象字段策略与角色授权'
  UNION ALL SELECT 7, 4, '字段权限保存API', 'system:fieldPermission:api:save',
         'POST', '/system/fieldPermission', '保存字段策略与角色授权'
  UNION ALL SELECT 8, 4, '字段权限生效API', 'system:fieldPermission:api:effective',
         'GET', '/system/fieldPermission/effective', '当前用户生效字段权限'
) seed
CROSS JOIN (
  SELECT id FROM sys_resource
  WHERE tenant_id = 1 AND del_flag = 0 AND perms = 'system:fieldPermission:list'
  ORDER BY id LIMIT 1
) parent
WHERE NOT EXISTS (
  SELECT 1 FROM sys_resource
  WHERE tenant_id = 1 AND del_flag = 0 AND perms = seed.perms
);

INSERT INTO sys_role_resource (tenant_id, role_id, resource_id, create_time)
SELECT DISTINCT sr.tenant_id, sr.role_id, target.id, CURRENT_TIMESTAMP
FROM sys_role_resource sr
INNER JOIN sys_resource source
        ON source.tenant_id = sr.tenant_id AND source.id = sr.resource_id AND source.del_flag = 0
INNER JOIN sys_resource target
        ON target.tenant_id = sr.tenant_id AND target.del_flag = 0
       AND target.perms LIKE 'system:fieldPermission%'
WHERE sr.tenant_id = 1
  AND source.perms IN ('system:role:edit', 'system:role:list', '*:*:*')
  AND NOT EXISTS (
    SELECT 1 FROM sys_role_resource existing
    WHERE existing.tenant_id = sr.tenant_id
      AND existing.role_id = sr.role_id
      AND existing.resource_id = target.id
  );

INSERT INTO sys_role_resource (tenant_id, role_id, resource_id, create_time)
SELECT DISTINCT existing.tenant_id, existing.role_id, platform.id, CURRENT_TIMESTAMP
FROM sys_role_resource existing
INNER JOIN sys_resource field_menu
        ON field_menu.id = existing.resource_id
       AND field_menu.perms = 'system:fieldPermission:list'
       AND field_menu.del_flag = 0
CROSS JOIN (
  SELECT id FROM sys_resource
  WHERE tenant_id = 1 AND resource_type = 1 AND del_flag = 0 AND client_code = 'pc'
    AND (
      resource_name = '平台管理'
      OR resource_name = '系统管理'
      OR perms = 'system'
      OR path = '/system'
    )
  ORDER BY CASE
    WHEN resource_name = '平台管理' THEN 0
    WHEN resource_name = '系统管理' THEN 1
    WHEN path = '/system' THEN 2
    ELSE 3
  END, id
  LIMIT 1
) platform
WHERE NOT EXISTS (
  SELECT 1 FROM sys_role_resource parent_grant
  WHERE parent_grant.tenant_id = existing.tenant_id
    AND parent_grant.role_id = existing.role_id
    AND parent_grant.resource_id = platform.id
);
