ALTER TABLE sys_tenant ADD COLUMN tenant_status INT DEFAULT 1;
ALTER TABLE sys_tenant ADD COLUMN expire_time TIMESTAMP;
CREATE TABLE sys_user_role (tenant_id BIGINT, user_id BIGINT, role_id BIGINT);

UPDATE sys_role SET data_scope = 4 WHERE id = 13;
UPDATE sys_role SET data_scope = 6 WHERE id = 14;
INSERT INTO sys_role (id, tenant_id, role_name, org_scope_type, data_scope, role_status)
VALUES (16, 1, '历史租户角色', 1, 6, 1),
       (17, 1, '财务自定义数据角色', 2, 5, 1),
       (18, 1, '历史页面角色', 1, 7, 1),
       (19, 1, '历史默认角色', 1, 6, 1),
       (28, 2, '第二租户历史角色', 1, 6, 1),
       (30, 2, '标准租户角色', 1, 2, 1);
INSERT INTO sys_role_org (id, tenant_id, role_id, org_id) VALUES (17, 1, 17, 74);
INSERT INTO sys_role_data_scope (id, tenant_id, role_id, org_id) VALUES (16, 1, 16, 74), (17, 1, 17, 74);

INSERT INTO sys_role_module_data_scope (id, tenant_id, role_id, module_code, data_scope)
VALUES (501, 1, 11, 'ai:business:purchase_record', 5),
       (502, 1, 16, 'ai:business:purchase_record', 6),
       (503, 1, 18, 'ai:business:purchase_record', 6),
       (504, 1, 14, 'disabled:module', 6),
       (505, 2, 28, 'system:department', 6),
       (506, 2, 30, 'system:department', 2),
       (507, 1, 16, 'already:tenant', 6),
       (508, 1, 11, 'already:tenant', 2),
       (509, 2, 11, 'foreign:override', 6),
       (510, 1, 16, ' ', 6),
       (511, 1, 17, 'already:tenant', 2);

-- 普通用户 22 同时是第二租户的有效成员。全局管理员和停用成员保留了相同的角色关系。
INSERT INTO sys_user (id, tenant_id, username, user_type, user_status)
VALUES (27, 1, 'inactive-membership', 2, 1), (31, 1, 'system-admin', 0, 1);
INSERT INTO sys_user_tenant (tenant_id, user_id, member_type, status)
VALUES (2, 22, 2, 1), (1, 27, 2, 0), (1, 31, 2, 1);
INSERT INTO sys_user_org (tenant_id, user_id, org_id, is_main)
VALUES (2, 22, 75, 1), (1, 23, 74, 0), (1, 27, 73, 1), (1, 31, 73, 1);
INSERT INTO sys_user_role (tenant_id, user_id, role_id) VALUES (1, 23, 16);

INSERT INTO sys_user_org_role (tenant_id, user_id, org_id, role_id)
VALUES (1, 22, 73, 16), (1, 22, 73, 18), (1, 22, 73, 14), (1, 22, 73, 17),
       (1, 22, 74, 16), (1, 22, 74, 17), (1, 22, 76, 11), (1, 22, 76, 16),
       (1, 24, 73, 16), (1, 24, 73, 19), (1, 23, 74, 16),
       (2, 22, 75, 13), (2, 22, 75, 28), (2, 22, 75, 11),
       (2, 25, 75, 28), (2, 25, 75, 30),
       (1, 21, 73, 11), (1, 21, 73, 16), (1, 26, 73, 16),
       (1, 27, 73, 11), (1, 27, 73, 16), (1, 31, 73, 11), (1, 31, 73, 16);

CREATE USER scope_preview_reader PASSWORD '';
GRANT SELECT ON sys_tenant, sys_user, sys_user_tenant, sys_user_org, sys_user_org_role,
    sys_org, sys_role, sys_role_org, sys_role_data_scope, sys_role_module_data_scope TO scope_preview_reader;
