-- 通用字段级权限：字段策略 + 角色授权（HIDE/MASK）

CREATE TABLE IF NOT EXISTS `sys_field_access_policy` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `tenant_id` bigint NOT NULL DEFAULT '1' COMMENT '租户编号',
  `object_code` varchar(128) NOT NULL COMMENT '业务对象编码（configKey / module_business）',
  `field_code` varchar(128) NOT NULL COMMENT '字段编码（camelCase）',
  `mode` varchar(32) NOT NULL DEFAULT 'RESTRICTED' COMMENT 'OPEN / RESTRICTED',
  `unauthorized_action` varchar(16) NOT NULL DEFAULT 'HIDE' COMMENT 'HIDE / MASK',
  `mask_rule` varchar(32) DEFAULT NULL COMMENT 'PHONE/ID_CARD/EMAIL/NAME/BANK_CARD/ALL_STAR/CUSTOM',
  `mask_pattern` varchar(64) DEFAULT NULL COMMENT 'CUSTOM 掩码模板，如 ****',
  `field_label` varchar(128) DEFAULT NULL COMMENT '字段显示名（配置台展示）',
  `remark` varchar(500) DEFAULT NULL COMMENT '备注',
  `create_by` bigint DEFAULT NULL COMMENT '创建人ID',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门ID',
  `update_by` bigint DEFAULT NULL COMMENT '更新人ID',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `del_flag` bigint NOT NULL DEFAULT 0 COMMENT '删除标志：0正常',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tenant_object_field` (`tenant_id`, `object_code`, `field_code`, `del_flag`),
  KEY `idx_field_policy_object` (`tenant_id`, `object_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='字段访问策略（无权限 HIDE/MASK）';

CREATE TABLE IF NOT EXISTS `sys_role_field_permission` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `tenant_id` bigint NOT NULL DEFAULT '1' COMMENT '租户编号',
  `role_id` bigint NOT NULL COMMENT '角色ID',
  `object_code` varchar(128) NOT NULL COMMENT '业务对象编码',
  `field_code` varchar(128) NOT NULL COMMENT '字段编码',
  `can_view` tinyint NOT NULL DEFAULT 1 COMMENT '是否可看明文：0否 1是',
  `can_edit` tinyint NOT NULL DEFAULT 0 COMMENT '是否可写：0否 1是',
  `create_by` bigint DEFAULT NULL COMMENT '创建人ID',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `create_dept` bigint DEFAULT NULL COMMENT '创建部门ID',
  `update_by` bigint DEFAULT NULL COMMENT '更新人ID',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `del_flag` bigint NOT NULL DEFAULT 0 COMMENT '删除标志：0正常',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tenant_role_object_field` (`tenant_id`, `role_id`, `object_code`, `field_code`, `del_flag`),
  KEY `idx_role_field_object` (`tenant_id`, `object_code`, `field_code`),
  KEY `idx_role_field_role` (`tenant_id`, `role_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色字段明文/编辑授权';

-- 菜单：系统管理下「字段权限」
SET @system_menu_id := COALESCE(
  (
    SELECT id FROM sys_resource
    WHERE tenant_id = 1 AND resource_type = 1 AND del_flag = 0
      AND (perms = 'system' OR path = '/system' OR resource_name = '系统管理')
    ORDER BY id LIMIT 1
  ),
  0
);

INSERT INTO sys_resource (
  tenant_id, resource_name, parent_id, resource_type, path, component, sort,
  is_external, open_target, is_public, menu_status, visible, perms,
  api_method, api_url, keep_alive, always_show, remark,
  create_by, create_time, update_by, update_time, create_dept, client_code, del_flag
)
SELECT 1, '字段权限', @system_menu_id, 2, '/system/field-permission', 'system/field-permission/index', 86,
       0, '_self', 0, 1, 1, 'system:fieldPermission:list',
       NULL, NULL, 0, 0, '通用字段级权限配置',
       1, NOW(), 1, NOW(), 1, 'pc', 0
WHERE @system_menu_id > 0
  AND NOT EXISTS (
    SELECT 1 FROM sys_resource
    WHERE tenant_id = 1 AND del_flag = 0 AND perms = 'system:fieldPermission:list'
  );

SET @field_perm_menu_id := COALESCE(
  (
    SELECT id FROM sys_resource
    WHERE tenant_id = 1 AND del_flag = 0 AND perms = 'system:fieldPermission:list'
    ORDER BY id LIMIT 1
  ),
  0
);

INSERT INTO sys_resource (
  tenant_id, resource_name, parent_id, resource_type, sort,
  is_external, open_target, is_public, menu_status, visible, perms,
  api_method, api_url, keep_alive, always_show, remark,
  create_by, create_time, update_by, update_time, create_dept, client_code, del_flag
)
SELECT 1, seed.resource_name, @field_perm_menu_id, seed.resource_type, seed.sort,
       0, '_self', 0, 1, 1, seed.perms,
       seed.api_method, seed.api_url, 0, 0, seed.remark,
       1, NOW(), 1, NOW(), 1, 'pc', 0
FROM (
  SELECT 1 sort, 3 resource_type, '字段权限查询' resource_name, 'system:fieldPermission:query' perms,
         NULL api_method, NULL api_url, '查询字段权限配置' remark
  UNION ALL
  SELECT 2, 3, '字段权限新增', 'system:fieldPermission:add', NULL, NULL, '新增字段策略'
  UNION ALL
  SELECT 3, 3, '字段权限修改', 'system:fieldPermission:edit', NULL, NULL, '修改字段策略与角色授权'
  UNION ALL
  SELECT 4, 3, '字段权限删除', 'system:fieldPermission:remove', NULL, NULL, '删除字段策略'
  UNION ALL
  SELECT 5, 4, '字段权限列表API', 'system:fieldPermission:api:list',
         'GET', '/system/fieldPermission/list', '分页/按对象查询策略'
  UNION ALL
  SELECT 6, 4, '字段权限详情API', 'system:fieldPermission:api:detail',
         'GET', '/system/fieldPermission/*', '查询对象字段策略与角色授权'
  UNION ALL
  SELECT 7, 4, '字段权限保存API', 'system:fieldPermission:api:save',
         'POST', '/system/fieldPermission', '保存字段策略与角色授权'
  UNION ALL
  SELECT 8, 4, '字段权限生效API', 'system:fieldPermission:api:effective',
         'GET', '/system/fieldPermission/effective', '当前用户生效字段权限'
) seed
WHERE @field_perm_menu_id > 0
  AND NOT EXISTS (
    SELECT 1 FROM sys_resource
    WHERE tenant_id = 1 AND del_flag = 0 AND perms = seed.perms
  );

INSERT INTO sys_role_resource (tenant_id, role_id, resource_id, create_time)
SELECT DISTINCT sr.tenant_id, sr.role_id, target.id, NOW()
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
