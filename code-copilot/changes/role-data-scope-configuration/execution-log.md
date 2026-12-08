# 执行记录

## 后端

- `mvn -o -pl forge-admin-server -am compile -DskipTests` 通过。
- 使用 `mvn -o -pl forge-admin-server -am -Pdev,enable-tests -Dtest=DataScopeServiceImplTest,DataScopeFailClosedTest,DataScopeFlowRelatedVisibilityTest,DataScopeInterceptorTest,DynamicDataScopeServiceTest,SysRoleAccessPolicyTest,SysUserAssignmentPolicyTest,SysRoleServiceImplScopedPermissionTest,RolePermissionPreviewHttpTest -Dsurefire.failIfNoSpecifiedTests=false test`，54 项通过。其中 10 项启动本地服务，以测试库和普通成员会话发起 HTTP 请求，覆盖员工列表、详情、导出及低代码权限预览。

## 前端

- 对本轮变更文件执行 `pnpm lint:fix`，通过。
- `pnpm test src/views/app-center/__tests__/role-permission-settings.spec.js src/views/app-center/__tests__/application-permission-utils.spec.js src/components/ai-form/quick-create/__tests__/quickCreateUtils.spec.js src/views/system/__tests__/role-permission-navigation.spec.js`，38 项通过。
- `pnpm build` 通过，产物写入临时目录并检查入口文件。
- 在本地浏览器挂载项目的角色管理与授权组件，以测试数据点击「新增角色」，预选「业务角色」和「个人数据」。历史值 `6` 的选择框回显「本租户数据（历史配置）」。在授权组件点「覆盖为本组织数据」，再点「继承角色默认（个人数据）」，页面范围和来源即时更新。

## 质量门禁

- `python3 scripts/quality-gate.py check --changed-only --allow-stale` 通过。
- 全仓 `pnpm quality:check` 报告 27 项未收录、9 项加重及 816 项过期基线记录。新增和加重项位于本轮变更之外。
