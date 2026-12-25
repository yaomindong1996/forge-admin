-- 为动态 CRUD、代码生成、数据连接和 Excel 增强接口登记 API 资源。
-- 授权按来源动作、客户端和租户逐项映射；禁止来源与目标笛卡尔积。
-- 读权限不授写权限；Excel 按钮只补给管理员；重跑保持幂等。

INSERT INTO sys_resource (
  tenant_id, resource_name, parent_id, resource_type, sort,
  is_external, open_target, is_public, menu_status, visible, perms, api_method, api_url,
  keep_alive, always_show, remark, create_by, create_time, update_by, update_time, create_dept, client_code, del_flag
)
SELECT 1, seed.resource_name, COALESCE(parent.id, 0), seed.resource_type, seed.sort,
       0, '_self', 0, 1, 1, seed.perms, seed.api_method, seed.api_url,
       0, 0, seed.remark, 1, CURRENT_TIMESTAMP, 1, CURRENT_TIMESTAMP, 1, seed.client_code, 0
FROM (
  SELECT 3 AS resource_type, 2 AS parent_type, 1 AS sort, 'Excel导入' AS resource_name, 'system:excel:import' AS perms, CAST(NULL AS VARCHAR) AS api_method, CAST(NULL AS VARCHAR) AS api_url, 'Excel导入按钮' AS remark, 'system' AS parent_perms, 'pc' AS client_code
  UNION ALL SELECT 3, 2, 2, 'Excel导出', 'system:excel:export', NULL, NULL, 'Excel导出按钮', 'system', 'pc'
  UNION ALL SELECT 4, 2, 11, '动态CRUD查询API', 'ai:crud:api:get', 'GET', '/ai/crud/*/**', '动态CRUD查询接口', 'ai:crud-config:list', 'pc'
  UNION ALL SELECT 4, 2, 12, '动态CRUD创建API', 'ai:crud:api:create', 'POST', '/ai/crud/*', '动态CRUD创建接口', 'ai:crud-config:list', 'pc'
  UNION ALL SELECT 4, 2, 13, '动态CRUD写入API', 'ai:crud:api:post', 'POST', '/ai/crud/*/**', '动态CRUD写入接口', 'ai:crud-config:list', 'pc'
  UNION ALL SELECT 4, 2, 14, '动态CRUD更新API', 'ai:crud:api:put', 'PUT', '/ai/crud/*', '动态CRUD更新接口', 'ai:crud-config:list', 'pc'
  UNION ALL SELECT 4, 2, 15, '动态CRUD删除API', 'ai:crud:api:delete', 'DELETE', '/ai/crud/*/*', '动态CRUD删除接口', 'ai:crud-config:list', 'pc'
  UNION ALL SELECT 4, 2, 21, '动态CRUD查询API-H5', 'ai:crud:api:get', 'GET', '/ai/crud/*/**', '动态CRUD查询接口', 'ai:crud-config:list', 'h5'
  UNION ALL SELECT 4, 2, 22, '动态CRUD创建API-H5', 'ai:crud:api:create', 'POST', '/ai/crud/*', '动态CRUD创建接口', 'ai:crud-config:list', 'h5'
  UNION ALL SELECT 4, 2, 23, '动态CRUD写入API-H5', 'ai:crud:api:post', 'POST', '/ai/crud/*/**', '动态CRUD写入接口', 'ai:crud-config:list', 'h5'
  UNION ALL SELECT 4, 2, 24, '动态CRUD更新API-H5', 'ai:crud:api:put', 'PUT', '/ai/crud/*', '动态CRUD更新接口', 'ai:crud-config:list', 'h5'
  UNION ALL SELECT 4, 2, 25, '动态CRUD删除API-H5', 'ai:crud:api:delete', 'DELETE', '/ai/crud/*/*', '动态CRUD删除接口', 'ai:crud-config:list', 'h5'
  UNION ALL SELECT 4, 2, 31, '代码生成单层查询API', 'ai:lowcode:api:generator-get', 'GET', '/generator/*', '代码生成列表和详情接口', 'ai:lowcode:code-preview', 'pc'
  UNION ALL SELECT 4, 2, 32, '代码生成库表API', 'ai:lowcode:api:generator-db-list', 'GET', '/generator/db/list', '代码生成库表接口', 'ai:lowcode:code-preview', 'pc'
  UNION ALL SELECT 4, 2, 33, '代码生成预览API', 'ai:lowcode:api:generator-preview', 'GET', '/generator/preview/*', '代码生成预览接口', 'ai:lowcode:code-preview', 'pc'
  UNION ALL SELECT 4, 2, 34, '代码生成下载API', 'ai:lowcode:api:generator-download', 'GET', '/generator/download/*', '代码生成下载接口', 'ai:lowcode:code-download', 'pc'
  UNION ALL SELECT 4, 2, 35, '代码生成批量下载API', 'ai:lowcode:api:generator-batch-download', 'POST', '/generator/batchDownload', '代码生成批量下载接口', 'ai:lowcode:code-download', 'pc'
  UNION ALL SELECT 4, 2, 36, '代码生成导入API', 'ai:lowcode:api:generator-import', 'POST', '/generator/importTable', '代码生成导入接口', 'ai:lowcode:deploy-ddl', 'pc'
  UNION ALL SELECT 4, 2, 37, '代码生成指定源导入API', 'ai:lowcode:api:generator-import-ds', 'POST', '/generator/importTable/*', '代码生成指定数据源导入接口', 'ai:lowcode:deploy-ddl', 'pc'
  UNION ALL SELECT 4, 2, 38, '代码生成编辑API', 'ai:lowcode:api:generator-edit', 'POST', '/generator/edit', '代码生成编辑接口', 'ai:lowcode:deploy-ddl', 'pc'
  UNION ALL SELECT 4, 2, 39, '代码生成删除API', 'ai:lowcode:api:generator-remove', 'POST', '/generator/remove', '代码生成删除接口', 'ai:lowcode:deploy-ddl', 'pc'
  UNION ALL SELECT 4, 2, 40, '代码生成建表API', 'ai:lowcode:api:generator-execute-sql', 'POST', '/generator/executeSql', '代码生成建表接口', 'ai:lowcode:deploy-ddl', 'pc'
  UNION ALL SELECT 4, 2, 41, '代码生成Schema导入API', 'ai:lowcode:api:generator-import-schema', 'POST', '/generator/ai/importSchema', '代码生成Schema导入接口', 'ai:lowcode:deploy-ddl', 'pc'
  UNION ALL SELECT 4, 2, 42, '代码生成字段推荐API', 'ai:lowcode:api:generator-recommend', 'POST', '/generator/ai/recommendColumns', '代码生成字段推荐接口', 'ai:lowcode:ai-generate', 'pc'
  UNION ALL SELECT 4, 2, 43, '代码生成Schema推断API', 'ai:lowcode:api:generator-nl-schema', 'POST', '/generator/ai/nlToSchema', '代码生成Schema推断接口', 'ai:lowcode:ai-generate', 'pc'
  UNION ALL SELECT 4, 2, 44, '代码生成Schema追问API', 'ai:lowcode:api:generator-nl-refine', 'POST', '/generator/ai/nlToSchemaRefine', '代码生成Schema追问接口', 'ai:lowcode:ai-generate', 'pc'
  UNION ALL SELECT 4, 2, 51, '数据连接分页API', 'data:connection:api:page', 'GET', '/data/connection/page', '数据连接分页接口', 'data:connection:list', 'pc'
  UNION ALL SELECT 4, 2, 52, '数据连接列表API', 'data:connection:api:list', 'GET', '/data/connection/list', '数据连接列表接口', 'data:connection:list', 'pc'
  UNION ALL SELECT 4, 2, 53, '数据连接详情API', 'data:connection:api:detail', 'GET', '/data/connection/*', '数据连接详情接口', 'data:connection:query', 'pc'
  UNION ALL SELECT 4, 2, 54, '数据连接表清单API', 'data:connection:api:tables', 'GET', '/data/connection/*/tables', '数据连接表清单接口', 'data:connection:query', 'pc'
  UNION ALL SELECT 4, 2, 55, '数据连接字段API', 'data:connection:api:fields', 'GET', '/data/connection/*/tables/*/fields', '数据连接字段接口', 'data:connection:query', 'pc'
  UNION ALL SELECT 4, 2, 56, '数据连接新增API', 'data:connection:api:add', 'POST', '/data/connection', '数据连接新增接口', 'data:connection:add', 'pc'
  UNION ALL SELECT 4, 2, 57, '数据连接修改API', 'data:connection:api:edit', 'PUT', '/data/connection', '数据连接修改接口', 'data:connection:edit', 'pc'
  UNION ALL SELECT 4, 2, 58, '数据连接删除API', 'data:connection:api:remove', 'DELETE', '/data/connection/*', '数据连接删除接口', 'data:connection:remove', 'pc'
  UNION ALL SELECT 4, 2, 59, '数据连接临时测试API', 'data:connection:api:test-temp', 'POST', '/data/connection/test', '数据连接临时测试接口', 'data:connection:test', 'pc'
  UNION ALL SELECT 4, 2, 60, '数据连接保存测试API', 'data:connection:api:test-saved', 'POST', '/data/connection/*/test', '数据连接保存测试接口', 'data:connection:test', 'pc'
  UNION ALL SELECT 4, 3, 71, 'Excel导入模板API', 'system:excel:api:template', 'GET', '/api/excel/template/*', 'Excel导入模板接口', 'system:excel:import', 'pc'
  UNION ALL SELECT 4, 3, 72, 'Excel导入提交API', 'system:excel:api:import', 'POST', '/api/excel/import/*', 'Excel导入提交接口', 'system:excel:import', 'pc'
  UNION ALL SELECT 4, 3, 73, 'Excel导入错误报告API', 'system:excel:api:error-report', 'GET', '/api/excel/error-report/*', 'Excel导入错误报告接口', 'system:excel:import', 'pc'
  UNION ALL SELECT 4, 3, 74, 'Excel导出提交API', 'system:excel:api:export-submit', 'POST', '/api/excel/async-export/*', 'Excel异步导出提交接口', 'system:excel:export', 'pc'
  UNION ALL SELECT 4, 3, 75, 'Excel导出查询API', 'system:excel:api:export-query', 'GET', '/api/excel/async-export/**', 'Excel异步导出查询接口', 'system:excel:export', 'pc'
) seed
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
SELECT DISTINCT mapped.tenant_id, mapped.role_id, target.id, CURRENT_TIMESTAMP
FROM (
  SELECT sr.tenant_id, sr.role_id, source.client_code, 'ai:crud:api:get' AS target_perms
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  WHERE source.client_code = 'pc'
    AND (
      source.perms = 'ai:crud-config:list'
      OR (source.perms LIKE 'ai:crud:%' AND source.perms NOT LIKE 'ai:crud:api:%' AND source.perms NOT LIKE 'ai:crud:h5:%')
    )
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, source.client_code, crud_write.target_perms
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  INNER JOIN (
    SELECT 'ai:crud:api:create' AS target_perms
    UNION ALL SELECT 'ai:crud:api:post'
    UNION ALL SELECT 'ai:crud:api:put'
    UNION ALL SELECT 'ai:crud:api:delete'
  ) crud_write ON TRUE
  WHERE source.client_code = 'pc'
    AND source.perms LIKE 'ai:crud:%'
    AND source.perms NOT LIKE 'ai:crud:api:%'
    AND source.perms NOT LIKE 'ai:crud:h5:%'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, source.client_code, 'ai:crud:api:get'
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  WHERE source.client_code = 'h5' AND source.perms LIKE 'ai:crud:h5:%'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, source.client_code, crud_write_h5.target_perms
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  INNER JOIN (
    SELECT 'ai:crud:api:create' AS target_perms
    UNION ALL SELECT 'ai:crud:api:post'
    UNION ALL SELECT 'ai:crud:api:put'
    UNION ALL SELECT 'ai:crud:api:delete'
  ) crud_write_h5 ON TRUE
  WHERE source.client_code = 'h5' AND source.perms LIKE 'ai:crud:h5:%'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, 'pc', preview_api.target_perms
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  INNER JOIN (
    SELECT 'ai:lowcode:api:generator-get' AS target_perms
    UNION ALL SELECT 'ai:lowcode:api:generator-db-list'
    UNION ALL SELECT 'ai:lowcode:api:generator-preview'
  ) preview_api ON TRUE
  WHERE source.perms = 'ai:lowcode:code-preview'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, 'pc', download_api.target_perms
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  INNER JOIN (
    SELECT 'ai:lowcode:api:generator-download' AS target_perms
    UNION ALL SELECT 'ai:lowcode:api:generator-batch-download'
  ) download_api ON TRUE
  WHERE source.perms = 'ai:lowcode:code-download'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, 'pc', ddl_api.target_perms
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  INNER JOIN (
    SELECT 'ai:lowcode:api:generator-import' AS target_perms
    UNION ALL SELECT 'ai:lowcode:api:generator-import-ds'
    UNION ALL SELECT 'ai:lowcode:api:generator-edit'
    UNION ALL SELECT 'ai:lowcode:api:generator-remove'
    UNION ALL SELECT 'ai:lowcode:api:generator-execute-sql'
    UNION ALL SELECT 'ai:lowcode:api:generator-import-schema'
  ) ddl_api ON TRUE
  WHERE source.perms = 'ai:lowcode:deploy-ddl'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, 'pc', ai_api.target_perms
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  INNER JOIN (
    SELECT 'ai:lowcode:api:generator-recommend' AS target_perms
    UNION ALL SELECT 'ai:lowcode:api:generator-nl-schema'
    UNION ALL SELECT 'ai:lowcode:api:generator-nl-refine'
  ) ai_api ON TRUE
  WHERE source.perms = 'ai:lowcode:ai-generate'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, 'pc', connection_list_api.target_perms
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  INNER JOIN (
    SELECT 'data:connection:api:page' AS target_perms
    UNION ALL SELECT 'data:connection:api:list'
  ) connection_list_api ON TRUE
  WHERE source.perms = 'data:connection:list'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, 'pc', connection_query_api.target_perms
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  INNER JOIN (
    SELECT 'data:connection:api:detail' AS target_perms
    UNION ALL SELECT 'data:connection:api:tables'
    UNION ALL SELECT 'data:connection:api:fields'
  ) connection_query_api ON TRUE
  WHERE source.perms = 'data:connection:query'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, 'pc', 'data:connection:api:add'
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  WHERE source.perms = 'data:connection:add'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, 'pc', 'data:connection:api:edit'
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  WHERE source.perms = 'data:connection:edit'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, 'pc', 'data:connection:api:remove'
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  WHERE source.perms = 'data:connection:remove'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, 'pc', connection_test_api.target_perms
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  INNER JOIN (
    SELECT 'data:connection:api:test-temp' AS target_perms
    UNION ALL SELECT 'data:connection:api:test-saved'
  ) connection_test_api ON TRUE
  WHERE source.perms = 'data:connection:test'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, 'pc', excel_import_api.target_perms
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  INNER JOIN (
    SELECT 'system:excel:api:template' AS target_perms
    UNION ALL SELECT 'system:excel:api:import'
    UNION ALL SELECT 'system:excel:api:error-report'
  ) excel_import_api ON TRUE
  WHERE source.perms = 'system:excel:import'
  UNION ALL
  SELECT sr.tenant_id, sr.role_id, 'pc', excel_export_api.target_perms
  FROM sys_role_resource sr
  INNER JOIN sys_resource source ON source.id = sr.resource_id AND source.del_flag = 0
  INNER JOIN (
    SELECT 'system:excel:api:export-submit' AS target_perms
    UNION ALL SELECT 'system:excel:api:export-query'
  ) excel_export_api ON TRUE
  WHERE source.perms = 'system:excel:export'
  UNION ALL
  SELECT 1, admin_role.id, target.client_code, target.perms
  FROM sys_role admin_role
  INNER JOIN sys_resource target
          ON target.tenant_id = 1 AND target.del_flag = 0
         AND target.perms IN (
           'system:excel:import', 'system:excel:export',
           'ai:crud:api:get', 'ai:crud:api:create', 'ai:crud:api:post', 'ai:crud:api:put', 'ai:crud:api:delete',
           'ai:lowcode:api:generator-get', 'ai:lowcode:api:generator-db-list', 'ai:lowcode:api:generator-preview',
           'ai:lowcode:api:generator-download', 'ai:lowcode:api:generator-batch-download',
           'ai:lowcode:api:generator-import', 'ai:lowcode:api:generator-import-ds',
           'ai:lowcode:api:generator-edit', 'ai:lowcode:api:generator-remove',
           'ai:lowcode:api:generator-execute-sql', 'ai:lowcode:api:generator-import-schema',
           'ai:lowcode:api:generator-recommend', 'ai:lowcode:api:generator-nl-schema',
           'ai:lowcode:api:generator-nl-refine',
           'data:connection:api:page', 'data:connection:api:list', 'data:connection:api:detail',
           'data:connection:api:tables', 'data:connection:api:fields', 'data:connection:api:add',
           'data:connection:api:edit', 'data:connection:api:remove',
           'data:connection:api:test-temp', 'data:connection:api:test-saved',
           'system:excel:api:template', 'system:excel:api:import', 'system:excel:api:error-report',
           'system:excel:api:export-submit', 'system:excel:api:export-query'
         )
  WHERE admin_role.tenant_id = 1 AND admin_role.role_key = 'admin' AND admin_role.del_flag = 0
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
