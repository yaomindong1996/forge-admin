-- 通用字段级权限：字段策略 + 角色授权（HIDE/MASK）
SET QUOTED_IDENTIFIER ON;
SET ANSI_NULLS ON;
GO

IF OBJECT_ID(N'sys_field_access_policy', N'U') IS NULL
BEGIN
    CREATE TABLE sys_field_access_policy (
        id                   bigint IDENTITY(1,1) NOT NULL PRIMARY KEY,
        tenant_id            bigint        NOT NULL CONSTRAINT DF_field_policy_tenant DEFAULT (1),
        object_code          nvarchar(128) NOT NULL,
        field_code           nvarchar(128) NOT NULL,
        mode                 nvarchar(32)  NOT NULL CONSTRAINT DF_field_policy_mode DEFAULT (N'RESTRICTED'),
        unauthorized_action  nvarchar(16)  NOT NULL CONSTRAINT DF_field_policy_action DEFAULT (N'HIDE'),
        mask_rule            nvarchar(32)  NULL,
        mask_pattern         nvarchar(64)  NULL,
        field_label          nvarchar(128) NULL,
        remark               nvarchar(500) NULL,
        create_by            bigint NULL,
        create_time          datetime2 NOT NULL CONSTRAINT DF_field_policy_ctime DEFAULT (SYSUTCDATETIME()),
        create_dept          bigint NULL,
        update_by            bigint NULL,
        update_time          datetime2 NOT NULL CONSTRAINT DF_field_policy_utime DEFAULT (SYSUTCDATETIME()),
        del_flag             bigint NOT NULL CONSTRAINT DF_field_policy_del DEFAULT (0)
    );
    CREATE UNIQUE INDEX uk_tenant_object_field
        ON sys_field_access_policy (tenant_id, object_code, field_code, del_flag);
    CREATE INDEX idx_field_policy_object
        ON sys_field_access_policy (tenant_id, object_code);
END
GO

IF OBJECT_ID(N'sys_role_field_permission', N'U') IS NULL
BEGIN
    CREATE TABLE sys_role_field_permission (
        id           bigint IDENTITY(1,1) NOT NULL PRIMARY KEY,
        tenant_id    bigint        NOT NULL CONSTRAINT DF_role_field_tenant DEFAULT (1),
        role_id      bigint        NOT NULL,
        object_code  nvarchar(128) NOT NULL,
        field_code   nvarchar(128) NOT NULL,
        can_view     smallint      NOT NULL CONSTRAINT DF_role_field_view DEFAULT (1),
        can_edit     smallint      NOT NULL CONSTRAINT DF_role_field_edit DEFAULT (0),
        create_by    bigint NULL,
        create_time  datetime2 NOT NULL CONSTRAINT DF_role_field_ctime DEFAULT (SYSUTCDATETIME()),
        create_dept  bigint NULL,
        update_by    bigint NULL,
        update_time  datetime2 NOT NULL CONSTRAINT DF_role_field_utime DEFAULT (SYSUTCDATETIME()),
        del_flag     bigint NOT NULL CONSTRAINT DF_role_field_del DEFAULT (0)
    );
    CREATE UNIQUE INDEX uk_tenant_role_object_field
        ON sys_role_field_permission (tenant_id, role_id, object_code, field_code, del_flag);
    CREATE INDEX idx_role_field_object
        ON sys_role_field_permission (tenant_id, object_code, field_code);
    CREATE INDEX idx_role_field_role
        ON sys_role_field_permission (tenant_id, role_id);
END
GO
