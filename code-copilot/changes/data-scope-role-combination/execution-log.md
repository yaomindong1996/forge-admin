# 执行记录

## 编译与权限回归

- `mvn -o -pl forge-admin-server,forge-app-server,forge-flow/forge-flow-server -am compile -DskipTests -B -ntp` 通过。
- 使用 Java 17、Byte Buddy 测试代理和 `mvn -o -pl forge-admin-server -am -Pdev,enable-tests -Dtest=DataScopeServiceImplTest,DataScopeFailClosedTest,DataScopeFlowRelatedVisibilityTest,DataScopeInterceptorTest,DynamicDataScopeServiceTest,SysRoleAccessPolicyTest,SysUserAssignmentPolicyTest,SysRoleServiceImplScopedPermissionTest,RolePermissionPreviewHttpTest,RoleFieldPermissionHttpTest -Dsurefire.failIfNoSpecifiedTests=false test -B -ntp`，64 项通过。14 项 HTTP 用例绑定本地随机端口，使用 H2 隔离数据库。
- 普通成员在兼容模式下走原组织范围。启用按维度合并后，员工管理的预览、列表、详情和 Excel 对应 `EMP-001` 与 `EMP-002`。已核对跨租户、同区划无关联及跨区划的记录均被排除。
- 发布的采购页面在 PC 和 H5 使用相同组合范围。列表、详情、Excel 对应 `PO-001` 与 `PO-005`。范围内记录可编辑，区划外记录的编辑请求被拒绝。
- 组合条件测试核对了省级及其后代、自定义组织参数、页面覆盖、失效角色、缺少区划映射和流程经手记录的读写边界。

## 质量检查

- Lizard 1.26.1 使用临时安装目录。对本轮调整的合并、SQL 谓词和记录标记方法检查复杂度，均符合项目阈值。
- 全仓 `pnpm quality:check` 报 59 项未录入、33 项加重和 29 项过期基线。其中低代码预览的 `previewOperations` 和 `resolveMount` 已与 `HEAD` 对照，复杂度分别为 24 和 16，前后一致。质量基线保留。
- `python3 scripts/docs-check.py` 和本次变更相关路径的 `git diff --check` 通过。
