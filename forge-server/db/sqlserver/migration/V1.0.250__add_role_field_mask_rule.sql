IF COL_LENGTH(N'dbo.sys_role_field_permission', N'mask_rule') IS NULL
BEGIN
    ALTER TABLE dbo.sys_role_field_permission ADD mask_rule varchar(16) NULL;
END;

IF COL_LENGTH(N'dbo.sys_role_field_permission', N'mask_pattern') IS NULL
BEGIN
    ALTER TABLE dbo.sys_role_field_permission ADD mask_pattern nvarchar(64) NULL;
END;
