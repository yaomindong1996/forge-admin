CREATE TABLE ai_report_data_dataset_row_scope (
    id BIGINT PRIMARY KEY, tenant_id BIGINT, dataset_id BIGINT, enabled INT, scope_mode VARCHAR(32),
    tenant_column VARCHAR(80), org_column VARCHAR(80), user_column VARCHAR(80), region_column VARCHAR(80),
    region_strategy VARCHAR(32), remark VARCHAR(80), create_by BIGINT, create_time TIMESTAMP,
    create_dept BIGINT, update_by BIGINT, update_time TIMESTAMP, UNIQUE (tenant_id, dataset_id)
);

INSERT INTO ai_report_data_dataset_row_scope (id, tenant_id, dataset_id, enabled, scope_mode,
        tenant_column, org_column, user_column, region_column, region_strategy)
VALUES (1, 1, 801, 1, 'SYSTEM_DATA_SCOPE', 'tenant_id', 'department_id', 'owner_id', 'region_code', 'SELF_AND_DESCENDANTS'),
       (2, 1, 802, 1, 'SYSTEM_DATA_SCOPE', 'd.tenant_id', 'd.department_id', 'd.owner_id', 'd.region_code', 'SELF_AND_DESCENDANTS'),
       (3, 1, 803, 1, 'SYSTEM_DATA_SCOPE', 'd.tenant_id', 'd.department_id', 'd.owner_id', 'd.region_code', 'SELF_AND_DESCENDANTS');

INSERT INTO sys_resource (id, tenant_id, parent_id, resource_name, resource_type, perms, client_code, api_method, api_url)
VALUES (8011, 1, 0, '数据集运行查询', 4, 'dataset:runtime:query', 'pc', 'POST', '/data/dataset/runtime/query');
INSERT INTO sys_role_resource (tenant_id, role_id, resource_id) VALUES (1, 11, 8011);
