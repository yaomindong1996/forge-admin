-- sys_region_code 是平台共享字典，无 tenant_id / create_by。
UPDATE sys_data_scope_config
SET user_id_column = '',
    org_id_column = '',
    tenant_id_column = '',
    region_code_column = 'code',
    user_region_column = 'code',
    user_table_alias = '',
    update_time = CURRENT_TIMESTAMP
WHERE del_flag = 0
  AND (
        mapper_method = 'com.mdframe.forge.plugin.system.mapper.SysRegionMapper.listSysRegion'
     OR resource_code = 'system:listSysRegion'
  )
  AND (
        COALESCE(tenant_id_column, '') <> ''
     OR COALESCE(user_id_column, '') <> ''
     OR COALESCE(org_id_column, '') <> ''
     OR COALESCE(region_code_column, '') <> 'code'
     OR COALESCE(user_region_column, '') <> 'code'
  );
