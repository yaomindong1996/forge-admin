# 执行记录

## 2026-12-08

- 刷新了远端引用。当前工作区与 `origin/main` 在指引和偏好文件上有修改重叠，本轮基于本地 `main` 的 `4adc3d6da`。
- Java 17 下，`mvn -o -pl forge-admin-server -am compile -DskipTests` 通过。随后执行 `mvn -o -pl forge-admin-server -am -Penable-tests -Dtest=DataScopeServiceImplTest,DataScopeFailClosedTest,DataScopeFlowRelatedVisibilityTest,DataScopeInterceptorTest,DynamicDataScopeServiceTest,SysRoleAccessPolicyTest,SysUserAssignmentPolicyTest,SysRoleServiceImplScopedPermissionTest,RolePermissionPreviewHttpTest -Dsurefire.failIfNoSpecifiedTests=false -Dserver.address=127.0.0.1 test`，52 项通过。HTTP 用例使用随机环回端口和 H2 内存库，密钥引导文件设到临时目录。10 项 HTTP 用例覆盖员工管理与采购的列表、详情、导出，以及 H5 原生页面和门户。角色解析用例确认旧 `6` 单独生效时仍是本租户数据，与 `3` 并存时仍采用本组织范围。
- 在 H2 的 MySQL、PostgreSQL 和 MSSQLServer 模式执行盘点脚本，各得到四组预期结果。三个新增核查原因均有夹具覆盖。真实库盘点和原生数据库迁移验证留待数据迁移阶段。
- `git diff --check -- forge-server`、`python3 scripts/docs-check.py` 和 `python3 scripts/quality-gate.py check --changed-only --allow-stale` 通过。全仓质量检查仍报告本轮范围外的 27 项新增、9 项加重和 816 项过期基线记录。
