ALTER TABLE sys_role_field_permission ADD COLUMN IF NOT EXISTS mask_rule varchar(16);
ALTER TABLE sys_role_field_permission ADD COLUMN IF NOT EXISTS mask_pattern varchar(64);
