-- 角色数据范围迁移前盘点。使用只读账号在 Forge Admin 主库执行。
-- 适用于 V1.0.254 之前的历史编码。执行 V1.0.254 后按独立组织范围编码核对配置。
-- MySQL、PostgreSQL、SQL Server 共用。只返回配置及关联摘要。

-- 1. 默认范围与页面覆盖。configured_scope 表示配置的含义，用户生效结果仍取决于其角色与组织。
WITH custom_org_counts AS (
    SELECT c.tenant_id, c.role_id, COUNT(DISTINCT c.org_id) AS custom_org_count
    FROM sys_role_data_scope c
    GROUP BY c.tenant_id, c.role_id
), configured_scopes AS (
    SELECT r.tenant_id, r.id AS role_id, r.role_name, r.role_status,
           'ROLE_DEFAULT' AS scope_source, NULL AS module_code, r.data_scope AS scope_code,
           r.data_scope AS role_default_code
    FROM sys_role r
    WHERE r.del_flag = 0
    UNION ALL
    SELECT r.tenant_id, r.id, r.role_name, r.role_status,
           'PAGE_OVERRIDE', m.module_code, m.data_scope, r.data_scope
    FROM sys_role_module_data_scope m
    JOIN sys_role r ON r.id = m.role_id AND r.tenant_id = m.tenant_id AND r.del_flag = 0
)
SELECT s.tenant_id, s.role_id, s.role_name, s.role_status, s.scope_source, s.module_code,
       s.scope_code, s.role_default_code, COALESCE(c.custom_org_count, 0) AS custom_org_count,
       CASE
           WHEN s.scope_code IS NULL THEN 'UNSET'
           WHEN s.scope_code = 1 THEN 'ALL'
           WHEN s.scope_code IN (2, 6) THEN 'TENANT_ALL'
           WHEN s.scope_code = 3 THEN 'ORG'
           WHEN s.scope_code = 4 THEN 'ORG_AND_CHILD'
           WHEN s.scope_code = 5 AND COALESCE(c.custom_org_count, 0) > 0 THEN 'CUSTOM'
           WHEN s.scope_code = 5 THEN 'SELF'
           WHEN s.scope_code = 7 THEN 'REGION'
           ELSE 'UNKNOWN'
       END AS configured_scope,
       CASE
           WHEN s.scope_code = 6 THEN 'REVIEW_LEGACY_TENANT_ORDER'
           WHEN s.scope_code = 5 AND COALESCE(c.custom_org_count, 0) > 0 THEN 'REVIEW_CUSTOM_ORGANIZATIONS'
           WHEN s.scope_code NOT IN (1, 2, 3, 4, 5, 6, 7) THEN 'REVIEW_UNKNOWN_CODE'
       END AS migration_review
FROM configured_scopes s
LEFT JOIN custom_org_counts c ON c.tenant_id = s.tenant_id AND c.role_id = s.role_id
ORDER BY s.tenant_id, s.role_id, s.scope_source DESC, s.module_code;

-- 2. 自定义组织关联候选。无引用或关系异常的行需要人工核对使用场景。
WITH custom_links AS (
    SELECT c.tenant_id, c.role_id, c.org_id,
           CASE
               WHEN r.id IS NULL OR r.del_flag <> 0 THEN 'ROLE_MISSING'
               WHEN r.tenant_id <> c.tenant_id THEN 'ROLE_TENANT_MISMATCH'
               WHEN o.id IS NULL OR o.del_flag <> 0 THEN 'ORG_MISSING'
               WHEN o.tenant_id <> c.tenant_id THEN 'ORG_TENANT_MISMATCH'
               WHEN r.data_scope = 5 OR EXISTS (
                   SELECT 1 FROM sys_role_module_data_scope m
                   WHERE m.role_id = r.id AND m.tenant_id = r.tenant_id AND m.data_scope = 5
               ) THEN 'SCOPE_5_IN_USE'
               ELSE 'NO_SCOPE_5'
           END AS link_status
    FROM sys_role_data_scope c
    LEFT JOIN sys_role r ON r.id = c.role_id
    LEFT JOIN sys_org o ON o.id = c.org_id
)
SELECT tenant_id, role_id, org_id, link_status
FROM custom_links
ORDER BY tenant_id, role_id, org_id;

-- 3. 无法关联到当前租户有效角色配置的页面覆盖。
SELECT m.tenant_id, m.role_id, m.module_code, m.data_scope AS scope_code
FROM sys_role_module_data_scope m
WHERE NOT EXISTS (
    SELECT 1 FROM sys_role r
    WHERE r.id = m.role_id AND r.tenant_id = m.tenant_id AND r.del_flag = 0
)
ORDER BY m.tenant_id, m.role_id, m.module_code;

-- 4. 按租户和绑定方式统计多角色与不同默认编码。同一用户可以出现在两种绑定方式中。
WITH role_assignments AS (
    SELECT tenant_id, org_id, user_id, role_id, 'ORGANIZATION' AS assignment_source
    FROM sys_user_org_role
    UNION ALL
    SELECT tenant_id, NULL AS org_id, user_id, role_id, 'DIRECT' AS assignment_source
    FROM sys_user_role
), member_roles AS (
    SELECT b.tenant_id, b.org_id, b.user_id,
           b.assignment_source,
           COUNT(DISTINCT b.role_id) AS role_count,
           COUNT(DISTINCT CASE WHEN r.data_scope = 6 THEN 2 ELSE r.data_scope END) AS default_scope_count
    FROM role_assignments b
    JOIN sys_role r ON r.tenant_id = b.tenant_id AND r.id = b.role_id
        AND r.del_flag = 0 AND r.role_status = 1
    GROUP BY b.tenant_id, b.assignment_source, b.org_id, b.user_id
)
SELECT tenant_id, assignment_source, COUNT(*) AS multi_role_memberships,
       SUM(CASE WHEN default_scope_count > 1 THEN 1 ELSE 0 END) AS mixed_default_memberships
FROM member_roles
WHERE role_count > 1
GROUP BY tenant_id, assignment_source
ORDER BY tenant_id, assignment_source;
