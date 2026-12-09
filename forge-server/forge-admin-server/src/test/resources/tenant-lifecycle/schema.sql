-- Minimal MySQL-compatible schema for the isolated tenant lifecycle HTTP tests.

CREATE TABLE sys_tenant (
    package_id bigint, id bigint NOT NULL AUTO_INCREMENT, tenant_name varchar(100) NOT NULL,
    contact_person varchar(50) DEFAULT NULL, contact_phone varchar(20) DEFAULT NULL, user_limit int DEFAULT '0',
    tenant_status tinyint NOT NULL DEFAULT '1', expire_time datetime DEFAULT NULL, tenant_desc varchar(500) DEFAULT NULL,
    create_by bigint DEFAULT NULL, create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP, update_by bigint DEFAULT NULL,
    update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, browser_icon varchar(255) DEFAULT NULL, browser_title varchar(100) DEFAULT NULL,
    system_name varchar(100) DEFAULT NULL, system_logo varchar(255) DEFAULT NULL, system_intro varchar(500) DEFAULT NULL,
    copyright_info varchar(200) DEFAULT NULL, system_layout varchar(50) DEFAULT 'default', system_theme varchar(50) DEFAULT 'light',
    theme_config text DEFAULT NULL, create_dept bigint unsigned DEFAULT NULL, default_business_datasource_id bigint DEFAULT NULL,
    default_business_datasource_code varchar(64) DEFAULT NULL, del_flag bigint NOT NULL DEFAULT '0', PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_name_active (tenant_name,del_flag)
);

CREATE TABLE sys_tenant_package (
    id bigint NOT NULL AUTO_INCREMENT, package_code varchar(64) NOT NULL, package_name varchar(128) NOT NULL,
    package_status tinyint NOT NULL DEFAULT 1, is_default tinyint NOT NULL DEFAULT 0, description varchar(500) DEFAULT NULL,
    sort int NOT NULL DEFAULT 0, remark varchar(500) DEFAULT NULL, create_by bigint DEFAULT NULL,
    create_time datetime DEFAULT NULL, create_dept bigint DEFAULT NULL, update_by bigint DEFAULT NULL,
    update_time datetime DEFAULT NULL, del_flag bigint NOT NULL DEFAULT 0, PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_package_code_active (package_code, del_flag)
);

CREATE TABLE sys_tenant_package_item (
    id bigint NOT NULL AUTO_INCREMENT, package_id bigint NOT NULL, item_type varchar(32) NOT NULL,
    item_code varchar(128) NOT NULL, item_value text DEFAULT NULL, sort int NOT NULL DEFAULT 0,
    create_by bigint DEFAULT NULL, create_time datetime DEFAULT NULL, create_dept bigint DEFAULT NULL,
    update_by bigint DEFAULT NULL, update_time datetime DEFAULT NULL, del_flag bigint NOT NULL DEFAULT 0,
    PRIMARY KEY (id), UNIQUE KEY uk_tenant_package_item (package_id, item_type, item_code, del_flag)
);

CREATE TABLE sys_tenant_package_grant (
    id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL, package_id bigint NOT NULL,
    package_code varchar(64) NOT NULL, snapshot_json mediumtext NOT NULL, grant_status varchar(32) NOT NULL DEFAULT 'ACTIVE',
    granted_at datetime NOT NULL, create_by bigint DEFAULT NULL, create_time datetime DEFAULT NULL,
    create_dept bigint DEFAULT NULL, update_by bigint DEFAULT NULL, update_time datetime DEFAULT NULL,
    del_flag bigint NOT NULL DEFAULT 0, PRIMARY KEY (id)
);

CREATE TABLE sys_user (
    allowed_clients varchar(100), id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL DEFAULT '0',
    username varchar(50) NOT NULL, real_name varchar(50) DEFAULT NULL, user_type tinyint DEFAULT '1',
    user_client varchar(20) DEFAULT NULL, email varchar(100) DEFAULT NULL, phone varchar(20) DEFAULT NULL,
    id_card varchar(18) DEFAULT NULL, gender tinyint DEFAULT '0', password varchar(100) NOT NULL,
    salt varchar(50) DEFAULT NULL, user_status tinyint NOT NULL DEFAULT '1', avatar varchar(255) DEFAULT NULL,
    region_code varchar(10) DEFAULT NULL, last_login_time datetime DEFAULT NULL, last_login_ip varchar(50) DEFAULT NULL,
    login_count int DEFAULT '0', force_password_change tinyint(1) NOT NULL DEFAULT '0', remark varchar(500) DEFAULT NULL,
    create_dept bigint DEFAULT NULL, create_by bigint DEFAULT NULL, create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by bigint DEFAULT NULL, update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, del_flag bigint NOT NULL DEFAULT '0',
    PRIMARY KEY (id), UNIQUE KEY sys_user_unique_active (tenant_id,username,del_flag)
);

CREATE TABLE sys_user_org (
    id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL DEFAULT '0', user_id bigint NOT NULL,
    org_id bigint NOT NULL, is_main tinyint DEFAULT '0', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id), UNIQUE KEY uk_user_org (tenant_id,user_id,org_id)
);

CREATE TABLE sys_user_org_role (
    id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL DEFAULT '1', user_id bigint NOT NULL,
    org_id bigint NOT NULL, role_id bigint NOT NULL, create_by bigint DEFAULT NULL,
    create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP, create_dept bigint DEFAULT NULL, update_by bigint DEFAULT NULL,
    update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, PRIMARY KEY (id), UNIQUE KEY uk_user_org_role (tenant_id,user_id,org_id,role_id)
);

CREATE TABLE sys_user_role (
    id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL DEFAULT '0', user_id bigint NOT NULL,
    role_id bigint NOT NULL, create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY (id),
    UNIQUE KEY uk_user_role (tenant_id,user_id,role_id)
);

CREATE TABLE sys_user_post (
    id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL DEFAULT '0', user_id bigint NOT NULL,
    post_id bigint NOT NULL, is_main tinyint DEFAULT '0', create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id), UNIQUE KEY uk_user_post (tenant_id,user_id,post_id)
);

CREATE TABLE sys_user_tenant (
    id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL, user_id bigint NOT NULL,
    member_type tinyint NOT NULL DEFAULT '2', is_default tinyint NOT NULL DEFAULT '0', status tinyint NOT NULL DEFAULT '1',
    create_by bigint DEFAULT NULL, create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP, create_dept bigint DEFAULT NULL,
    update_by bigint DEFAULT NULL, update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, PRIMARY KEY (id),
    UNIQUE KEY uk_user_tenant (tenant_id,user_id)
);

CREATE TABLE sys_org (
    id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL DEFAULT '0', org_code varchar(100) DEFAULT NULL,
    org_parent_code varchar(100) DEFAULT NULL, org_name varchar(100) NOT NULL, parent_id bigint NOT NULL DEFAULT '0',
    ancestors varchar(500) DEFAULT NULL, sort int DEFAULT '0', org_type varchar(64) DEFAULT '1',
    org_status tinyint NOT NULL DEFAULT '1', leader_id bigint DEFAULT NULL, leader_name varchar(50) DEFAULT NULL,
    phone varchar(20) DEFAULT NULL, address varchar(255) DEFAULT NULL, region_code varchar(30) DEFAULT NULL,
    remark varchar(500) DEFAULT NULL, create_by bigint DEFAULT NULL, create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by bigint DEFAULT NULL, update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, create_dept bigint unsigned DEFAULT NULL,
    del_flag bigint NOT NULL DEFAULT '0', PRIMARY KEY (id), UNIQUE KEY uk_tenant_org_name_active (tenant_id,org_name,del_flag)
);

CREATE TABLE sys_role (
    id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL DEFAULT '0', role_name varchar(50) NOT NULL,
    role_key varchar(100) NOT NULL, role_type int DEFAULT '1', org_scope_type tinyint NOT NULL DEFAULT '1',
    data_scope tinyint DEFAULT '1', sort int DEFAULT '0', role_status tinyint NOT NULL DEFAULT '1',
    is_system tinyint DEFAULT '0', remark varchar(500) DEFAULT NULL, create_by bigint DEFAULT NULL,
    create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP, update_by bigint DEFAULT NULL, update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    create_dept bigint unsigned DEFAULT NULL, del_flag bigint NOT NULL DEFAULT '0', PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_role_key_active (tenant_id,role_key,del_flag), UNIQUE KEY uk_tenant_role_name_active (tenant_id,role_name,del_flag)
);

CREATE TABLE sys_role_org (
    id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL DEFAULT '1', role_id bigint NOT NULL,
    org_id bigint NOT NULL, create_by bigint DEFAULT NULL, create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
    create_dept bigint DEFAULT NULL, update_by bigint DEFAULT NULL, update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id), UNIQUE KEY uk_role_org (tenant_id,role_id,org_id)
);

CREATE TABLE sys_role_resource (
    id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL DEFAULT '0', role_id bigint NOT NULL,
    resource_id bigint NOT NULL, create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP, PRIMARY KEY (id),
    UNIQUE KEY uk_role_resource (tenant_id,role_id,resource_id)
);

CREATE TABLE sys_post (
    id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL DEFAULT '0', post_code varchar(50) NOT NULL,
    org_id bigint NOT NULL, post_name varchar(100) NOT NULL, post_status tinyint NOT NULL DEFAULT '1',
    post_type tinyint DEFAULT '1', sort int DEFAULT '0', remark varchar(500) DEFAULT NULL,
    create_by bigint DEFAULT NULL, create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP, update_by bigint DEFAULT NULL,
    update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, create_dept bigint unsigned DEFAULT NULL, del_flag bigint NOT NULL DEFAULT '0',
    PRIMARY KEY (id), UNIQUE KEY uk_tenant_org_post_active (tenant_id,org_id,post_name,del_flag), UNIQUE KEY uk_tenant_post_code_active (tenant_id,post_code,del_flag)
);

CREATE TABLE sys_resource (
    feature_code varchar(64), id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL DEFAULT '0',
    resource_name varchar(100) NOT NULL, parent_id bigint NOT NULL DEFAULT '0', resource_type tinyint NOT NULL,
    sort int DEFAULT '0', path varchar(255) DEFAULT NULL, component varchar(255) DEFAULT NULL,
    is_external tinyint DEFAULT '0', sso_enabled tinyint DEFAULT '0', sso_target_client varchar(64) DEFAULT NULL,
    open_target varchar(20) DEFAULT '_self', is_public tinyint DEFAULT '0', menu_status tinyint DEFAULT '1',
    visible tinyint DEFAULT '1', perms varchar(100) DEFAULT NULL, icon varchar(100) DEFAULT NULL,
    api_method varchar(10) DEFAULT NULL, api_url varchar(255) DEFAULT NULL, keep_alive tinyint DEFAULT '0',
    always_show tinyint DEFAULT '0', redirect varchar(255) DEFAULT NULL, remark varchar(500) DEFAULT NULL,
    create_by bigint DEFAULT NULL, create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP, update_by bigint DEFAULT NULL,
    update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, create_dept bigint unsigned DEFAULT NULL, client_code varchar(50) DEFAULT 'pc',
    min_user_type int NOT NULL DEFAULT '2', del_flag bigint NOT NULL DEFAULT '0', PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_resource_active (tenant_id,resource_type,perms,del_flag)
);

CREATE TABLE sys_dict_data (
    dict_code bigint NOT NULL AUTO_INCREMENT, tenant_id bigint DEFAULT '0', dict_sort int DEFAULT '0',
    dict_label varchar(100) DEFAULT '', dict_value varchar(100) DEFAULT '', dict_type varchar(100) DEFAULT '',
    css_class varchar(100) DEFAULT NULL, list_class varchar(100) DEFAULT NULL, is_default char(1) DEFAULT 'N',
    parent_dict_code bigint unsigned DEFAULT NULL, linked_dict_type varchar(100) DEFAULT NULL, linked_dict_value varchar(100) DEFAULT NULL,
    dict_status tinyint DEFAULT '1', remark varchar(500) DEFAULT NULL, create_by bigint DEFAULT NULL,
    create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP, update_by bigint DEFAULT NULL, update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    create_dept bigint unsigned DEFAULT NULL, del_flag bigint NOT NULL DEFAULT '0', PRIMARY KEY (dict_code),
    UNIQUE KEY uk_tenant_dict_data_active (tenant_id,dict_type,dict_value,del_flag)
);

CREATE TABLE sys_dict_type (
    dict_id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint DEFAULT '0', dict_name varchar(100) DEFAULT '',
    dict_type varchar(100) DEFAULT '', dict_status tinyint DEFAULT '1', remark varchar(500) DEFAULT NULL,
    create_by bigint DEFAULT NULL, create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP, update_by bigint DEFAULT NULL,
    update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, create_dept bigint unsigned DEFAULT NULL, del_flag bigint NOT NULL DEFAULT '0',
    PRIMARY KEY (dict_id), UNIQUE KEY uk_tenant_dict_type_active (tenant_id,dict_type,del_flag)
);

CREATE TABLE sys_config (
    config_id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint DEFAULT '0', config_name varchar(100) DEFAULT '',
    config_key varchar(100) DEFAULT '', config_value varchar(500) DEFAULT '', config_type char(1) DEFAULT 'N',
    config_desc varchar(500) DEFAULT NULL, sort int DEFAULT '0', create_by bigint DEFAULT NULL,
    create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP, update_by bigint DEFAULT NULL, update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    create_dept bigint unsigned DEFAULT NULL, del_flag bigint NOT NULL DEFAULT '0', PRIMARY KEY (config_id),
    UNIQUE KEY uk_tenant_config_key_active (tenant_id,config_key,del_flag)
);

CREATE TABLE sys_message_template (
    id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL DEFAULT '0', template_code varchar(50) NOT NULL,
    template_name varchar(100) NOT NULL, type varchar(20) NOT NULL DEFAULT 'SYSTEM', title_template varchar(200) DEFAULT NULL,
    content_template text NOT NULL, default_channel varchar(20) DEFAULT 'WEB', enabled tinyint NOT NULL DEFAULT '1',
    remark varchar(500) DEFAULT NULL, create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP, update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    create_by bigint DEFAULT NULL, update_by bigint DEFAULT NULL, create_dept bigint unsigned DEFAULT NULL,
    del_flag bigint NOT NULL DEFAULT '0', PRIMARY KEY (id), UNIQUE KEY uk_tenant_code_active (tenant_id,template_code,del_flag)
);

CREATE TABLE sys_message_biz_type (
    id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL DEFAULT '0', biz_type varchar(50) NOT NULL,
    biz_name varchar(100) NOT NULL, jump_url varchar(500) DEFAULT NULL, jump_target varchar(20) DEFAULT '_self',
    icon varchar(100) DEFAULT NULL, sort int DEFAULT '0', enabled tinyint NOT NULL DEFAULT '1',
    remark varchar(500) DEFAULT NULL, create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP, update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    create_by bigint DEFAULT NULL, update_by bigint DEFAULT NULL, create_dept bigint unsigned DEFAULT NULL,
    del_flag bigint NOT NULL DEFAULT '0', PRIMARY KEY (id), UNIQUE KEY uk_tenant_type_active (tenant_id,biz_type,del_flag)
);

CREATE TABLE sys_flow_comment_phrase (
    id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL DEFAULT '1', owner_type tinyint NOT NULL DEFAULT '0',
    user_id bigint NOT NULL DEFAULT '0', scene varchar(16) NOT NULL DEFAULT 'ALL', content varchar(200) NOT NULL,
    sort_order int NOT NULL DEFAULT '0', status tinyint NOT NULL DEFAULT '1', create_by bigint DEFAULT NULL,
    create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP, create_dept bigint DEFAULT NULL, update_by bigint DEFAULT NULL,
    update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, del_flag bigint NOT NULL DEFAULT '0', PRIMARY KEY (id),
    UNIQUE KEY uk_flow_comment_phrase_content (tenant_id, owner_type, user_id, scene, content, del_flag)
);

CREATE TABLE sys_flow_spel_template (
    id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL DEFAULT '1', template_name varchar(100) NOT NULL,
    template_code varchar(50) NOT NULL, expression varchar(500) NOT NULL, description varchar(200) DEFAULT NULL,
    category varchar(50) DEFAULT 'general', example_params varchar(500) DEFAULT NULL, status int NOT NULL DEFAULT '1',
    sort int DEFAULT '100', remark varchar(500) DEFAULT NULL, create_by bigint DEFAULT NULL,
    create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP, update_by bigint DEFAULT NULL, update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted int DEFAULT '0', PRIMARY KEY (id), UNIQUE KEY uk_template_code (tenant_id,template_code)
);

CREATE TABLE sys_data_scope_config (
    id bigint NOT NULL AUTO_INCREMENT, tenant_id bigint NOT NULL DEFAULT '0', resource_code varchar(100) NOT NULL,
    resource_name varchar(100) DEFAULT NULL, mapper_method varchar(200) NOT NULL, table_alias varchar(50) DEFAULT 't',
    user_id_column text, org_id_column text, tenant_id_column text,
    region_code_column varchar(250) DEFAULT NULL, user_region_column varchar(200) DEFAULT NULL, user_table_alias varchar(100) DEFAULT NULL,
    flow_related_visible tinyint DEFAULT 0, flow_business_type varchar(100), record_id_column varchar(100),
    enabled tinyint DEFAULT '1', remark varchar(500) DEFAULT NULL, create_by bigint DEFAULT NULL,
    create_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP, update_by bigint DEFAULT NULL, update_time datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    create_dept bigint unsigned DEFAULT NULL, del_flag bigint NOT NULL DEFAULT '0', PRIMARY KEY (id),
    UNIQUE KEY uk_tenant_mapper_active (tenant_id,mapper_method,del_flag)
);

INSERT INTO sys_tenant (id, tenant_name) VALUES (1, '默认租户');
INSERT INTO sys_tenant_package (id, package_code, package_name, is_default)
VALUES (1, 'tenant-test', '基础开通套餐', 1);
INSERT INTO sys_tenant_package_item (package_id, item_type, item_code) VALUES
    (1, 'BOOTSTRAP', 'dictAndConfig'), (1, 'BOOTSTRAP', 'rootOrg'),
    (1, 'BOOTSTRAP', 'tenantAdminRole'), (1, 'BOOTSTRAP', 'messageTemplates'),
    (1, 'BOOTSTRAP', 'flowAssist'), (1, 'BOOTSTRAP', 'dataScopePresets');
INSERT INTO sys_tenant_package_item (package_id, item_type, item_code, item_value)
VALUES (1, 'RESOURCE', 'resourceIds', '[11]');
INSERT INTO sys_role (id, tenant_id, role_name, role_key, role_status, org_scope_type, data_scope)
VALUES (1, 1, '系统管理员', 'admin', 1, 1, 1);
INSERT INTO sys_resource (id, tenant_id, resource_name, parent_id, resource_type, path, api_method, api_url) VALUES
    (10, 1, '系统管理', 0, 1, '/system', NULL, NULL),
    (11, 1, '用户管理', 10, 2, '/system/user', NULL, NULL),
    (12, 1, '用户列表接口', 11, 4, NULL, 'GET', '/system/user/page'),
    (13, 1, '组织管理接口', 11, 4, NULL, 'POST', '/system/org/add'),
    (14, 1, '租户管理', 10, 2, '/system/tenant', NULL, NULL),
    (15, 1, '租户新增接口', 14, 4, NULL, 'POST', '/system/tenant/add');
INSERT INTO sys_role_resource (tenant_id, role_id, resource_id)
VALUES (1, 1, 10), (1, 1, 11), (1, 1, 12), (1, 1, 13), (1, 1, 14), (1, 1, 15);
INSERT INTO sys_dict_type (tenant_id, dict_name, dict_type) VALUES
    (1, '用户类型', 'sys_user_type'), (1, '用户状态', 'sys_user_status'),
    (1, '组织类型', 'sys_org_type'), (1, '模板自定义字典', 'tenant_custom');
INSERT INTO sys_dict_data (tenant_id, dict_type, dict_value, dict_label, dict_status) VALUES
    (1, 'sys_user_type', '1', '租户管理员', 1), (1, 'sys_user_type', '2', '普通用户', 1),
    (1, 'sys_user_status', '1', '正常', 1), (1, 'sys_user_status', '0', '禁用', 1),
    (1, 'sys_org_type', '1', '公司', 1), (1, 'sys_org_type', '2', '部门', 1),
    (1, 'tenant_custom', '1', '模板私有项', 1);
INSERT INTO sys_config (tenant_id, config_key, config_name, config_value)
VALUES (1, 'fixture.setting', '初始化配置', 'enabled');
INSERT INTO sys_message_biz_type (tenant_id, biz_type, biz_name)
VALUES (1, 'fixture_message', '初始化消息类型');
INSERT INTO sys_message_template (tenant_id, template_code, template_name, content_template)
VALUES (1, 'fixture_template', '初始化消息模板', '测试通知');
INSERT INTO sys_flow_comment_phrase (tenant_id, content) VALUES (1, '同意');
INSERT INTO sys_flow_spel_template (tenant_id, template_name, template_code, expression)
VALUES (1, '初始化表达式', 'fixture_expression', 'true');
INSERT INTO sys_data_scope_config (tenant_id, resource_code, resource_name, mapper_method)
VALUES (1, 'fixture_scope', '初始化数据范围', 'fixture.selectList');
