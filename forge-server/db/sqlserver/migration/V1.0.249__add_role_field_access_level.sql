IF COL_LENGTH(N'dbo.sys_role_field_permission', N'access_level') IS NULL
BEGIN
    ALTER TABLE dbo.sys_role_field_permission ADD access_level varchar(16) NULL;
END;
