-- 显式角色规则与存量的明文查看、编辑授权独立保存。
SET @role_field_access_exists = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'sys_role_field_permission'
      AND COLUMN_NAME = 'access_level'
);
SET @role_field_access_ddl = IF(@role_field_access_exists = 0,
    'ALTER TABLE sys_role_field_permission ADD COLUMN access_level varchar(16) NULL COMMENT ''角色字段访问级别''',
    'SELECT 1');
PREPARE role_field_access_stmt FROM @role_field_access_ddl;
EXECUTE role_field_access_stmt;
DEALLOCATE PREPARE role_field_access_stmt;
