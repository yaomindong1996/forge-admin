# 执行记录

## 构建与接口回归

- Java 17 下执行 `mvn -o -pl forge-admin-server,forge-report-server -am compile -DskipTests -B -ntp`，Admin、Report 及依赖模块编译通过。
- 使用 Java 17、Byte Buddy 测试代理和 `mvn -o -pl forge-admin-server,forge-report-server -am -Pdev,enable-tests -Dtest=DataQueryExecutorTest,DataQueryRuntimeCacheTest,DataDatasetRuntimeServiceTest,DatasetPrintDataProviderTest,DbDialectFactoryTest,DatasetRoleScopeHttpTest,RolePermissionPreviewHttpTest,DataScopeServiceImplTest,DataScopeInterceptorTest,DataScopeFlowRelatedVisibilityTest,DynamicDataScopeServiceTest,DataDatasetRowScopeServiceImplTest -Dsurefire.failIfNoSpecifiedTests=false test -B -ntp`，55 项通过。14 项 HTTP 用例通过本机随机端口运行，其中 3 项查询真实的数据集运行接口。
- 数据集接口使用平台库和仅包含业务表的独立 H2 库。普通成员在单表和 SQL 数据集均获得 `OWN-ROOT`、`ORG-CHILD`、`ORG-DESCENDANT`。跨租户、跨区划、同区划无关联记录均被排除。SQL 数据集缺少占位符时返回配置错误。
- 已证明相同条件可复用缓存。区划改为直接下级后返回两条，改为仅本级后返回一条。租户字段缺失时返回配置错误。平台角色范围收紧并刷新快照后，同一会话重新查询并只返回本人记录。
- 单测覆盖兼容模式、系统范围服务不可用、租户身份不匹配和打印取数调用。数据库验证使用隔离夹具。

## 质量检查

- 数据集 Mapper XML 和 POM 解析通过。数据集行权限按租户与数据集的唯一键读取。
- 文档检查和本轮路径的 `git diff --check` 通过。
- 全仓 `pnpm quality:check` 报 59 项未录入、33 项加重和 30 项过期基线。与上阶段完整门禁对比，本轮无新增或加重，数据集行权限方法复杂度降到阈值内。
