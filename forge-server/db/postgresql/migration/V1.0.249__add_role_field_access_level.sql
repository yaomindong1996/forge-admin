ALTER TABLE sys_role_field_permission ADD COLUMN IF NOT EXISTS access_level varchar(16);
COMMENT ON COLUMN sys_role_field_permission.access_level IS '角色字段访问级别';
