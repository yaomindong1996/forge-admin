-- sys_region_code 是平台共享字典，无 tenant_id / create_by。
UPDATE sys_data_scope_config
SET user_id_column = N'',
    org_id_column = N'',
    tenant_id_column = N'',
    region_code_column = N'code',
    user_region_column = N'code',
    user_table_alias = N'',
    update_time = SYSUTCDATETIME()
WHERE del_flag = 0
  AND (
        mapper_method = N'com.mdframe.forge.plugin.system.mapper.SysRegionMapper.listSysRegion'
     OR resource_code = N'system:listSysRegion'
  )
  AND (
        ISNULL(tenant_id_column, N'') <> N''
     OR ISNULL(user_id_column, N'') <> N''
     OR ISNULL(org_id_column, N'') <> N''
     OR ISNULL(region_code_column, N'') <> N'code'
     OR ISNULL(user_region_column, N'') <> N'code'
  );
