-- 使用只读账号在 Forge Admin 主库预演旧租户编码 6 归一为 2。
-- 此预演使用 V1.0.254 之前的历史编码和兼容优先级。
-- 每行是一种会改变范围的成员、组织和模块组合。DATASET 使用角色默认范围。
-- 仅比较范围类型。入口授权、业务字段映射及实际可见行仍以运行查询为准。
WITH member_roles AS (
    SELECT a.tenant_id, a.user_id, a.org_id, a.role_id, r.data_scope AS default_scope_code
    FROM sys_user_org_role a
    JOIN sys_tenant t ON t.id = a.tenant_id AND t.del_flag = 0 AND t.tenant_status = 1
        AND (t.expire_time IS NULL OR t.expire_time >= CURRENT_TIMESTAMP)
    JOIN sys_user u ON u.id = a.user_id AND u.del_flag = 0 AND u.user_status = 1
        AND COALESCE(u.user_type, 2) <> 0
    JOIN sys_user_tenant ut ON ut.tenant_id = a.tenant_id AND ut.user_id = a.user_id
        AND ut.status = 1 AND COALESCE(ut.member_type, 2) <> 1
    JOIN sys_user_org uo ON uo.tenant_id = a.tenant_id AND uo.user_id = a.user_id AND uo.org_id = a.org_id
    JOIN sys_role r ON r.tenant_id = a.tenant_id AND r.id = a.role_id AND r.role_status = 1 AND r.del_flag = 0
    WHERE r.org_scope_type = 1 OR EXISTS (
        SELECT 1 FROM sys_role_org ro
        WHERE ro.tenant_id = a.tenant_id AND ro.role_id = a.role_id AND ro.org_id = a.org_id
    )
), affected_modules AS (
    SELECT DISTINCT a.tenant_id, a.user_id, a.org_id, m.module_code
    FROM member_roles a
    JOIN sys_role_module_data_scope m ON m.tenant_id = a.tenant_id AND m.role_id = a.role_id
    WHERE m.data_scope = 6 AND LTRIM(RTRIM(m.module_code)) <> ''
), scope_choices AS (
    SELECT a.tenant_id, a.user_id, a.org_id, a.role_id,
           'PAGE_MODULE' AS target_type, p.module_code,
           COALESCE(m.data_scope, CASE WHEN a.default_scope_code NOT IN (1, 2, 6) THEN a.default_scope_code END) AS scope_code
    FROM affected_modules p
    JOIN member_roles a ON a.tenant_id = p.tenant_id AND a.user_id = p.user_id AND a.org_id = p.org_id
    LEFT JOIN sys_role_module_data_scope m ON m.tenant_id = a.tenant_id AND m.role_id = a.role_id
        AND m.module_code = p.module_code
    UNION ALL
    SELECT a.tenant_id, a.user_id, a.org_id, a.role_id,
           'DATASET', NULL AS module_code, a.default_scope_code
    FROM member_roles a
), custom_roles AS (
    SELECT DISTINCT tenant_id, role_id
    FROM sys_role_data_scope
    WHERE org_id IS NOT NULL
), scope_results AS (
    SELECT c.tenant_id, c.user_id, c.org_id, c.target_type, c.module_code,
           MIN(c.scope_code) AS before_scope_code,
           MIN(CASE WHEN c.scope_code = 6 THEN 2 ELSE c.scope_code END) AS after_scope_code,
           MAX(CASE WHEN c.scope_code = 5 AND r.role_id IS NOT NULL THEN 1 ELSE 0 END) AS has_custom_orgs,
           MIN(CASE WHEN c.scope_code = 6 THEN c.role_id END) AS example_legacy_role_id,
           COUNT(CASE WHEN c.scope_code = 6 THEN 1 END) AS legacy_role_count
    FROM scope_choices c
    LEFT JOIN custom_roles r ON r.tenant_id = c.tenant_id AND r.role_id = c.role_id
        AND c.target_type = 'PAGE_MODULE'
    GROUP BY c.tenant_id, c.user_id, c.org_id, c.target_type, c.module_code
)
SELECT s.tenant_id, s.user_id, u.username, s.org_id, o.org_name, s.target_type, s.module_code,
       s.before_scope_code,
       CASE
           WHEN s.before_scope_code = 3 THEN 'ORG'
           WHEN s.before_scope_code = 4 THEN 'ORG_AND_CHILD'
           WHEN s.has_custom_orgs = 1 THEN 'CUSTOM'
           ELSE 'SELF'
       END AS before_scope,
       s.after_scope_code, 'TENANT_ALL' AS after_scope,
       s.example_legacy_role_id, s.legacy_role_count,
       COUNT(*) OVER (PARTITION BY s.tenant_id, s.target_type, s.module_code) AS affected_context_count
FROM scope_results s
JOIN sys_user u ON u.id = s.user_id
LEFT JOIN sys_org o ON o.tenant_id = s.tenant_id AND o.id = s.org_id AND o.del_flag = 0
WHERE s.before_scope_code IN (3, 4, 5) AND s.after_scope_code = 2
ORDER BY s.tenant_id, s.target_type, s.module_code, s.org_id, s.user_id;
