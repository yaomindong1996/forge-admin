-- 单个角色可对同一字段设置独立的脱敏规则。
SET @role_mask_sql = IF(EXISTS (
    SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_role_field_permission' AND COLUMN_NAME = 'mask_rule'
), 'SELECT 1', 'ALTER TABLE sys_role_field_permission ADD COLUMN mask_rule varchar(16) NULL');
PREPARE role_mask_stmt FROM @role_mask_sql;
EXECUTE role_mask_stmt;
DEALLOCATE PREPARE role_mask_stmt;

SET @role_mask_sql = IF(EXISTS (
    SELECT 1 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_role_field_permission' AND COLUMN_NAME = 'mask_pattern'
), 'SELECT 1', 'ALTER TABLE sys_role_field_permission ADD COLUMN mask_pattern varchar(64) NULL');
PREPARE role_mask_stmt FROM @role_mask_sql;
EXECUTE role_mask_stmt;
DEALLOCATE PREPARE role_mask_stmt;
