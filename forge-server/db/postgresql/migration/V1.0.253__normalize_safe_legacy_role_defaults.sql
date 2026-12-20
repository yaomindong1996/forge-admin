-- 6 和 2 都表示本租户，旧值仍影响多角色排序。只处理未分配或仅由已确认的管理员持有的角色默认值。
UPDATE sys_role
SET data_scope = 2
WHERE data_scope = 6
  AND del_flag = 0
  AND NOT EXISTS (
      SELECT 1
      FROM (
          SELECT tenant_id, role_id, user_id FROM sys_user_org_role
          UNION ALL
          SELECT tenant_id, role_id, user_id FROM sys_user_role
      ) assignment
      LEFT JOIN sys_user u ON u.id = assignment.user_id AND u.del_flag = 0 AND u.user_status = 1
      LEFT JOIN sys_user_tenant m ON m.tenant_id = assignment.tenant_id AND m.user_id = assignment.user_id
          AND m.status = 1 AND m.member_type = 1
      WHERE assignment.role_id = sys_role.id
        AND (
            assignment.tenant_id IS NULL
            OR assignment.tenant_id <> sys_role.tenant_id
            OR u.id IS NULL
            OR (COALESCE(u.user_type, 2) <> 0 AND m.user_id IS NULL)
        )
  );
