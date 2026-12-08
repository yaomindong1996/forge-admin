# 执行记录

## 2026-12-08

- 本轮基于本地 `main` 的 `4adc3d6da`。远端 `a6af1eae6` 涉及工作区内已有修改的文件，本轮继续使用当前基线。
- Java 17 下执行 `mvn -o -pl forge-admin-server -am -Penable-tests -Dtest=DataScopeServiceImplTest,DataScopeFailClosedTest,DataScopeFlowRelatedVisibilityTest,DataScopeInterceptorTest,DynamicDataScopeServiceTest,SysRoleServiceImplScopedPermissionTest,RolePermissionPreviewHttpTest -Dsurefire.failIfNoSpecifiedTests=false -Dserver.address=127.0.0.1 test`。36 项通过，其中 10 项通过本地 HTTP 和内存数据库核对了员工管理、发布的低代码采购页及 H5 门户的预览与实际访问。解析单测覆盖同范围角色、页面覆盖、个人兜底和旧自定义组织。
- Node 20.19.0、pnpm 10.28.2。`pnpm lint:fix src/views/system/components/RolePermissionPreviewDialog.vue`、`pnpm build` 和角色导航、用户管理、系统管理界面三组 `pnpm test` 通过，前端测试共 37 项。
- 用浏览器点选普通成员和三个业务区块。预览组件以固定接口响应验证了页面覆盖、角色默认和旧接口范围摘要。
- H2 的 MySQL、PostgreSQL、MSSQLServer 模式各执行了盘点脚本的四条只读查询。结果覆盖旧编码、跨租户关联、孤立页面覆盖及两种多角色授权方式。真实数据库盘点和三种原生数据库验证留待迁移前进行。
- `python3 scripts/docs-check.py`、相关路径 `git diff --check` 和 `python3 scripts/quality-gate.py check --changed-only --allow-stale` 通过。全仓 `pnpm quality:check` 仍报告本轮之外的 27 项新增、9 项加重及 816 项过期基线记录。
