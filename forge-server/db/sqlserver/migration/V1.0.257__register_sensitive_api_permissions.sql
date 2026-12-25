-- 为动态 CRUD、代码生成、数据连接和 Excel 增强接口登记 API 资源。
-- 授权按来源动作、客户端和租户逐项映射；禁止来源与目标笛卡尔积。
-- 读权限不授写权限；Excel 按钮只补给管理员；重跑保持幂等。

INSERT INTO sys_resource (
  tenant_id, resource_name, parent_id, resource_type, sort,
  is_external, open_target, is_public, menu_status, visible, perms, api_method, api_url,
  keep_alive, always_show, remark, create_by, create_time, update_by, update_time, create_dept, client_code, del_flag
)
SELECT 1, seed.resource_name, COALESCE(parent.id, 0), seed.resource_type, seed.sort,
       0, N'_self', 0, 1, 1, seed.perms, seed.api_method, seed.api_url,
       0, 0, seed.remark, 1, SYSUTCDATETIME(), 1, SYSUTCDATETIME(), 1, seed.client_code, 0
FROM (VALUES
  (3, 2, 1, N'Excel导入', N'system:excel:import', CAST(NULL AS nvarchar(16)), CAST(NULL AS nvarchar(128)), N'Excel导入按钮', N'system', N'pc'),
  (3, 2, 2, N'Excel导出', N'system:excel:export', CAST(NULL AS nvarchar(16)), CAST(NULL AS nvarchar(128)), N'Excel导出按钮', N'system', N'pc'),
  (4, 2, 11, N'动态CRUD查询API', N'ai:crud:api:get', N'GET', N'/ai/crud/*/**', N'动态CRUD查询接口', N'ai:crud-config:list', N'pc'),
  (4, 2, 12, N'动态CRUD创建API', N'ai:crud:api:create', N'POST', N'/ai/crud/*', N'动态CRUD创建接口', N'ai:crud-config:list', N'pc'),
  (4, 2, 13, N'动态CRUD写入API', N'ai:crud:api:post', N'POST', N'/ai/crud/*/**', N'动态CRUD写入接口', N'ai:crud-config:list', N'pc'),
  (4, 2, 14, N'动态CRUD更新API', N'ai:crud:api:put', N'PUT', N'/ai/crud/*', N'动态CRUD更新接口', N'ai:crud-config:list', N'pc'),
  (4, 2, 15, N'动态CRUD删除API', N'ai:crud:api:delete', N'DELETE', N'/ai/crud/*/*', N'动态CRUD删除接口', N'ai:crud-config:list', N'pc'),
  (4, 2, 21, N'动态CRUD查询API-H5', N'ai:crud:api:get', N'GET', N'/ai/crud/*/**', N'动态CRUD查询接口', N'ai:crud-config:list', N'h5'),
  (4, 2, 22, N'动态CRUD创建API-H5', N'ai:crud:api:create', N'POST', N'/ai/crud/*', N'动态CRUD创建接口', N'ai:crud-config:list', N'h5'),
  (4, 2, 23, N'动态CRUD写入API-H5', N'ai:crud:api:post', N'POST', N'/ai/crud/*/**', N'动态CRUD写入接口', N'ai:crud-config:list', N'h5'),
  (4, 2, 24, N'动态CRUD更新API-H5', N'ai:crud:api:put', N'PUT', N'/ai/crud/*', N'动态CRUD更新接口', N'ai:crud-config:list', N'h5'),
  (4, 2, 25, N'动态CRUD删除API-H5', N'ai:crud:api:delete', N'DELETE', N'/ai/crud/*/*', N'动态CRUD删除接口', N'ai:crud-config:list', N'h5'),
  (4, 2, 31, N'代码生成单层查询API', N'ai:lowcode:api:generator-get', N'GET', N'/generator/*', N'代码生成列表和详情接口', N'ai:lowcode:code-preview', N'pc'),
  (4, 2, 32, N'代码生成库表API', N'ai:lowcode:api:generator-db-list', N'GET', N'/generator/db/list', N'代码生成库表接口', N'ai:lowcode:code-preview', N'pc'),
  (4, 2, 33, N'代码生成预览API', N'ai:lowcode:api:generator-preview', N'GET', N'/generator/preview/*', N'代码生成预览接口', N'ai:lowcode:code-preview', N'pc'),
  (4, 2, 34, N'代码生成下载API', N'ai:lowcode:api:generator-download', N'GET', N'/generator/download/*', N'代码生成下载接口', N'ai:lowcode:code-download', N'pc'),
  (4, 2, 35, N'代码生成批量下载API', N'ai:lowcode:api:generator-batch-download', N'POST', N'/generator/batchDownload', N'代码生成批量下载接口', N'ai:lowcode:code-download', N'pc'),
  (4, 2, 36, N'代码生成导入API', N'ai:lowcode:api:generator-import', N'POST', N'/generator/importTable', N'代码生成导入接口', N'ai:lowcode:deploy-ddl', N'pc'),
  (4, 2, 37, N'代码生成指定源导入API', N'ai:lowcode:api:generator-import-ds', N'POST', N'/generator/importTable/*', N'代码生成指定数据源导入接口', N'ai:lowcode:deploy-ddl', N'pc'),
  (4, 2, 38, N'代码生成编辑API', N'ai:lowcode:api:generator-edit', N'POST', N'/generator/edit', N'代码生成编辑接口', N'ai:lowcode:deploy-ddl', N'pc'),
  (4, 2, 39, N'代码生成删除API', N'ai:lowcode:api:generator-remove', N'POST', N'/generator/remove', N'代码生成删除接口', N'ai:lowcode:deploy-ddl', N'pc'),
  (4, 2, 40, N'代码生成建表API', N'ai:lowcode:api:generator-execute-sql', N'POST', N'/generator/executeSql', N'代码生成建表接口', N'ai:lowcode:deploy-ddl', N'pc'),
  (4, 2, 41, N'代码生成Schema导入API', N'ai:lowcode:api:generator-import-schema', N'POST', N'/generator/ai/importSchema', N'代码生成Schema导入接口', N'ai:lowcode:deploy-ddl', N'pc'),
  (4, 2, 42, N'代码生成字段推荐API', N'ai:lowcode:api:generator-recommend', N'POST', N'/generator/ai/recommendColumns', N'代码生成字段推荐接口', N'ai:lowcode:ai-generate', N'pc'),
  (4, 2, 43, N'代码生成Schema推断API', N'ai:lowcode:api:generator-nl-schema', N'POST', N'/generator/ai/nlToSchema', N'代码生成Schema推断接口', N'ai:lowcode:ai-generate', N'pc'),
  (4, 2, 44, N'代码生成Schema追问API', N'ai:lowcode:api:generator-nl-refine', N'POST', N'/generator/ai/nlToSchemaRefine', N'代码生成Schema追问接口', N'ai:lowcode:ai-generate', N'pc'),
  (4, 2, 51, N'数据连接分页API', N'data:connection:api:page', N'GET', N'/data/connection/page', N'数据连接分页接口', N'data:connection:list', N'pc'),
  (4, 2, 52, N'数据连接列表API', N'data:connection:api:list', N'GET', N'/data/connection/list', N'数据连接列表接口', N'data:connection:list', N'pc'),
  (4, 2, 53, N'数据连接详情API', N'data:connection:api:detail', N'GET', N'/data/connection/*', N'数据连接详情接口', N'data:connection:query', N'pc'),
  (4, 2, 54, N'数据连接表清单API', N'data:connection:api:tables', N'GET', N'/data/connection/*/tables', N'数据连接表清单接口', N'data:connection:query', N'pc'),
  (4, 2, 55, N'数据连接字段API', N'data:connection:api:fields', N'GET', N'/data/connection/*/tables/*/fields', N'数据连接字段接口', N'data:connection:query', N'pc'),
  (4, 2, 56, N'数据连接新增API', N'data:connection:api:add', N'POST', N'/data/connection', N'数据连接新增接口', N'data:connection:add', N'pc'),
  (4, 2, 57, N'数据连接修改API', N'data:connection:api:edit', N'PUT', N'/data/connection', N'数据连接修改接口', N'data:connection:edit', N'pc'),
  (4, 2, 58, N'数据连接删除API', N'data:connection:api:remove', N'DELETE', N'/data/connection/*', N'数据连接删除接口', N'data:connection:remove', N'pc'),
  (4, 2, 59, N'数据连接临时测试API', N'data:connection:api:test-temp', N'POST', N'/data/connection/test', N'数据连接临时测试接口', N'data:connection:test', N'pc'),
  (4, 2, 60, N'数据连接保存测试API', N'data:connection:api:test-saved', N'POST', N'/data/connection/*/test', N'数据连接保存测试接口', N'data:connection:test', N'pc'),
  (4, 3, 71, N'Excel导入模板API', N'system:excel:api:template', N'GET', N'/api/excel/template/*', N'Excel导入模板接口', N'system:excel:import', N'pc'),
  (4, 3, 72, N'Excel导入提交API', N'system:excel:api:import', N'POST', N'/api/excel/import/*', N'Excel导入提交接口', N'system:excel:import', N'pc'),
  (4, 3, 73, N'Excel导入错误报告API', N'system:excel:api:error-report', N'GET', N'/api/excel/error-report/*', N'Excel导入错误报告接口', N'system:excel:import', N'pc'),
  (4, 3, 74, N'Excel导出提交API', N'system:excel:api:export-submit', N'POST', N'/api/excel/async-export/*', N'Excel异步导出提交接口', N'system:excel:export', N'pc'),
  (4, 3, 75, N'Excel导出查询API', N'system:excel:api:export-query', N'GET', N'/api/excel/async-export/**', N'Excel异步导出查询接口', N'system:excel:export', N'pc')
) seed(resource_type, parent_type, sort, resource_name, perms, api_method, api_url, remark, parent_perms, client_code)
LEFT JOIN (
  SELECT tenant_id, resource_type, client_code, perms, MIN(id) AS id
  FROM sys_resource
  WHERE tenant_id = 1 AND del_flag = 0
  GROUP BY tenant_id, resource_type, client_code, perms
  HAVING COUNT(*) = 1
) parent
  ON parent.tenant_id = 1
 AND parent.resource_type = seed.parent_type
 AND parent.client_code = seed.client_code
 AND parent.perms = seed.parent_perms
WHERE NOT EXISTS (
  SELECT 1 FROM sys_resource existing
  WHERE existing.tenant_id = 1 AND existing.del_flag = 0
    AND existing.resource_type = seed.resource_type
    AND existing.client_code = seed.client_code
    AND existing.perms = seed.perms
);

INSERT INTO sys_role_resource (tenant_id, role_id, resource_id, create_time)
SELECT DISTINCT mapped.tenant_id, mapped.role_id, target.id, SYSUTCDATETIME()
FROM (
  SELECT sr.tenant_id, sr.role_id, source.client_code, N'ai:crud:api:get' AS target_perms
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  WHERE source.client_code = N'pc'
    AND (
      source.perms = N'ai:crud-config:list'
      OR (source.perms LIKE N'ai:crud:%' AND source.perms NOT LIKE N'ai:crud:api:%' AND source.perms NOT LIKE N'ai:crud:h5:%')
    )
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, source.client_code, crud_write.target_perms
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  INNER JOIN (VALUES
    (N'ai:crud:api:create'), (N'ai:crud:api:post'), (N'ai:crud:api:put'), (N'ai:crud:api:delete')
  ) crud_write(target_perms) ON 1 = 1
  WHERE source.client_code = N'pc'
    AND source.perms LIKE N'ai:crud:%'
    AND source.perms NOT LIKE N'ai:crud:api:%'
    AND source.perms NOT LIKE N'ai:crud:h5:%'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, source.client_code, N'ai:crud:api:get'
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  WHERE source.client_code = N'h5' AND source.perms LIKE N'ai:crud:h5:%'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, source.client_code, crud_write_h5.target_perms
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  INNER JOIN (VALUES
    (N'ai:crud:api:create'), (N'ai:crud:api:post'), (N'ai:crud:api:put'), (N'ai:crud:api:delete')
  ) crud_write_h5(target_perms) ON 1 = 1
  WHERE source.client_code = N'h5' AND source.perms LIKE N'ai:crud:h5:%'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, N'pc', preview_api.target_perms
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  INNER JOIN (VALUES
    (N'ai:lowcode:api:generator-get'), (N'ai:lowcode:api:generator-db-list'), (N'ai:lowcode:api:generator-preview')
  ) preview_api(target_perms) ON 1 = 1
  WHERE source.perms = N'ai:lowcode:code-preview'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, N'pc', download_api.target_perms
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  INNER JOIN (VALUES
    (N'ai:lowcode:api:generator-download'), (N'ai:lowcode:api:generator-batch-download')
  ) download_api(target_perms) ON 1 = 1
  WHERE source.perms = N'ai:lowcode:code-download'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, N'pc', ddl_api.target_perms
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  INNER JOIN (VALUES
    (N'ai:lowcode:api:generator-import'), (N'ai:lowcode:api:generator-import-ds'),
    (N'ai:lowcode:api:generator-edit'), (N'ai:lowcode:api:generator-remove'),
    (N'ai:lowcode:api:generator-execute-sql'), (N'ai:lowcode:api:generator-import-schema')
  ) ddl_api(target_perms) ON 1 = 1
  WHERE source.perms = N'ai:lowcode:deploy-ddl'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, N'pc', ai_api.target_perms
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  INNER JOIN (VALUES
    (N'ai:lowcode:api:generator-recommend'), (N'ai:lowcode:api:generator-nl-schema'), (N'ai:lowcode:api:generator-nl-refine')
  ) ai_api(target_perms) ON 1 = 1
  WHERE source.perms = N'ai:lowcode:ai-generate'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, N'pc', connection_list_api.target_perms
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  INNER JOIN (VALUES
    (N'data:connection:api:page'), (N'data:connection:api:list')
  ) connection_list_api(target_perms) ON 1 = 1
  WHERE source.perms = N'data:connection:list'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, N'pc', connection_query_api.target_perms
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  INNER JOIN (VALUES
    (N'data:connection:api:detail'), (N'data:connection:api:tables'), (N'data:connection:api:fields')
  ) connection_query_api(target_perms) ON 1 = 1
  WHERE source.perms = N'data:connection:query'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, N'pc', N'data:connection:api:add'
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  WHERE source.perms = N'data:connection:add'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, N'pc', N'data:connection:api:edit'
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  WHERE source.perms = N'data:connection:edit'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, N'pc', N'data:connection:api:remove'
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  WHERE source.perms = N'data:connection:remove'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, N'pc', connection_test_api.target_perms
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  INNER JOIN (VALUES
    (N'data:connection:api:test-temp'), (N'data:connection:api:test-saved')
  ) connection_test_api(target_perms) ON 1 = 1
  WHERE source.perms = N'data:connection:test'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, N'pc', excel_import_api.target_perms
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  INNER JOIN (VALUES
    (N'system:excel:api:template'), (N'system:excel:api:import'), (N'system:excel:api:error-report')
  ) excel_import_api(target_perms) ON 1 = 1
  WHERE source.perms = N'system:excel:import'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, N'pc', excel_export_api.target_perms
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  INNER JOIN (VALUES
    (N'system:excel:api:export-submit'), (N'system:excel:api:export-query')
  ) excel_export_api(target_perms) ON 1 = 1
  WHERE source.perms = N'system:excel:export'
  UNION ALL
  SELECT 1, admin_role.id, target.client_code, target.perms
  FROM sys_role admin_role
  INNER JOIN sys_resource target
          ON target.tenant_id = 1 AND target.del_flag = 0
         AND target.perms IN (
           N'system:excel:import', N'system:excel:export',
           N'ai:crud:api:get', N'ai:crud:api:create', N'ai:crud:api:post', N'ai:crud:api:put', N'ai:crud:api:delete',
           N'ai:lowcode:api:generator-get', N'ai:lowcode:api:generator-db-list', N'ai:lowcode:api:generator-preview',
           N'ai:lowcode:api:generator-download', N'ai:lowcode:api:generator-batch-download',
           N'ai:lowcode:api:generator-import', N'ai:lowcode:api:generator-import-ds',
           N'ai:lowcode:api:generator-edit', N'ai:lowcode:api:generator-remove',
           N'ai:lowcode:api:generator-execute-sql', N'ai:lowcode:api:generator-import-schema',
           N'ai:lowcode:api:generator-recommend', N'ai:lowcode:api:generator-nl-schema',
           N'ai:lowcode:api:generator-nl-refine',
           N'data:connection:api:page', N'data:connection:api:list', N'data:connection:api:detail',
           N'data:connection:api:tables', N'data:connection:api:fields', N'data:connection:api:add',
           N'data:connection:api:edit', N'data:connection:api:remove',
           N'data:connection:api:test-temp', N'data:connection:api:test-saved',
           N'system:excel:api:template', N'system:excel:api:import', N'system:excel:api:error-report',
           N'system:excel:api:export-submit', N'system:excel:api:export-query'
         )
  WHERE admin_role.tenant_id = 1 AND admin_role.role_key = N'admin' AND admin_role.del_flag = 0
) mapped
INNER JOIN sys_resource target
        ON target.tenant_id = 1 AND target.del_flag = 0
       AND target.perms = mapped.target_perms
       AND target.client_code = mapped.client_code
WHERE NOT EXISTS (
  SELECT 1 FROM sys_role_resource existing
  WHERE existing.tenant_id = mapped.tenant_id
    AND existing.role_id = mapped.role_id
    AND existing.resource_id = target.id
);
