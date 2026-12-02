-- 字段权限并入「数据权限配置」：隐藏独立菜单，避免入口分散

UPDATE sys_resource
SET visible = 0,
    menu_status = 0,
    path = N'/system/dataScopeConfig?tab=field',
    remark = N'已并入数据权限配置-字段权限 Tab，保留资源供权限与旧链接兼容',
    update_by = 1,
    update_time = SYSUTCDATETIME()
WHERE tenant_id = 1
  AND del_flag = 0
  AND perms = N'system:fieldPermission:list';
