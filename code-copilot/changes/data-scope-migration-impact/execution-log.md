# 执行记录

## 2026-12-08

- 刷新远端引用。本轮基于本地 `main` 的 `4adc3d6da`。远端 `a6af1eae6` 涉及工作区已有修改的指引文件。
- Java 17 下 `mvn -o -pl forge-admin-server -am compile -DskipTests` 通过。
- Java 17 下执行 `mvn -o -pl forge-admin-server -am -Penable-tests -Dtest=DataScopeMigrationImpactSqlTest,DataScopeServiceImplTest,DataScopeFailClosedTest,DataScopeFlowRelatedVisibilityTest,DataScopeInterceptorTest,DynamicDataScopeServiceTest,SysRoleAccessPolicyTest,SysUserAssignmentPolicyTest,SysRoleServiceImplScopedPermissionTest,RolePermissionPreviewHttpTest -Dsurefire.failIfNoSpecifiedTests=false -Dserver.address=127.0.0.1 test`，55 项通过。HTTP 用例使用内存库、临时加密引导文件与随机环回地址，测试进程随 Maven 结束。
- PostgreSQL、MySQL 和 MSSQLServer 三种 H2 兼容模式各返回预期的 8 条成员组织变化。只读测试账户可以执行预演，更新角色的验证请求被数据库拒绝。包含普通成员跨租户、指定组织、自定义组织、停用成员、已存在标准租户范围及历史直绑的情况。样例采购模块中，成员在研发部和财务部的原有范围分别为个人和自定义组织，归一后均为本租户范围。
- `git diff --check`（本轮路径）、`python3 scripts/docs-check.py` 和 `python3 scripts/quality-gate.py check --changed-only --allow-stale` 通过。全仓质量检查仍有本轮以外的 27 项新增、9 项加重和 816 项过期基线记录。
- 本轮交付只读预演 SQL 及验证。正式影响清单需基于目标库的实际角色配置生成。
