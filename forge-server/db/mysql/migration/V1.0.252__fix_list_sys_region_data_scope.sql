-- sys_region_code 是平台共享字典，无 tenant_id / create_by。
-- 历史环境或手工改配可能把 listSysRegion 配成按 tenant_id 过滤，
-- 租户管理员（TENANT_ALL）查询 /system/region/treeAll?dataRight=true 会报 Unknown column。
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
        IFNULL(tenant_id_column, '') <> ''
     OR IFNULL(user_id_column, '') <> ''
     OR IFNULL(org_id_column, '') <> ''
     OR IFNULL(region_code_column, '') <> 'code'
     OR IFNULL(user_region_column, '') <> 'code'
  );
