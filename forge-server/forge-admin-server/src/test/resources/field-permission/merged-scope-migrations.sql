INSERT INTO sys_data_scope_config (
    id, tenant_id, resource_code, mapper_method, tenant_id_column, user_id_column,
    org_id_column, region_code_column, user_region_column, enabled
) VALUES (92, 1, 'test:purchase', 'test.PurchaseMapper.list',
        'tenant_id', 'create_by', 'create_dept', 'region_code', 'area_code', 1);

INSERT INTO sys_role (id, tenant_id, role_key, is_system, data_scope, role_status, del_flag)
VALUES (71, 2, 'tenant_admin', 1, 1, 1, 0),
       (72, 1, 'tenant_admin', 1, 1, 1, 0),
       (73, 2, 'other_admin', 0, 1, 1, 0),
       (74, 2, 'tenant_admin', 1, 1, 1, 74);
