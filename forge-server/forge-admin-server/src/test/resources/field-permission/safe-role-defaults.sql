INSERT INTO sys_role (id, tenant_id, role_name, org_scope_type, data_scope, role_status, del_flag)
VALUES (31, 1, '租户管理员专用角色', 1, 6, 1, 0),
       (32, 1, '尚未分配角色', 1, 6, 1, 0),
       (33, 2, '系统管理员专用角色', 1, 6, 1, 0),
       (34, 1, '同时分配给管理员和普通成员', 1, 6, 1, 0),
       (35, 1, '有缺失账号的角色', 1, 6, 1, 0),
       (36, 1, '普通成员历史直绑角色', 1, 6, 1, 0),
       (37, 1, '已删除角色', 1, 6, 1, 37),
       (38, 1, '含跨租户异常绑定', 1, 6, 1, 0),
       (39, 1, '异租户入驻管理员角色', 1, 6, 1, 0),
       (40, 1, '仅绑定停用账号', 1, 6, 1, 0),
       (41, 1, '仅绑定停用成员', 1, 6, 1, 0),
       (42, 2, '缺少本租户管理员身份', 1, 6, 1, 0);

INSERT INTO sys_user (id, tenant_id, username, user_type, user_status)
VALUES (32, 2, 'tenant-admin-in-tenant-one', 2, 1),
       (33, 1, 'disabled-system-admin', 0, 0),
       (34, 1, 'disabled-tenant-member', 2, 1);
INSERT INTO sys_user_tenant (tenant_id, user_id, member_type, status)
VALUES (1, 32, 1, 1), (1, 34, 1, 0);

INSERT INTO sys_user_org_role (tenant_id, user_id, org_id, role_id)
VALUES (1, 21, 73, 31), (1, 21, 73, 34), (1, 22, 73, 34);
INSERT INTO sys_user_role (tenant_id, user_id, role_id)
VALUES (2, 31, 33), (1, 9999, 35), (1, 23, 36), (2, 31, 38),
       (1, 32, 39), (1, 33, 40), (1, 34, 41), (2, 32, 42);
INSERT INTO sys_role_module_data_scope (id, tenant_id, role_id, module_code, data_scope)
VALUES (601, 1, 31, 'admin:historical', 6);
