# 执行记录

## 2026-12-08

- 刷新远端后，以本地 `main` 的 `4adc3d6da` 开发。`node forge-server/scripts/db/next-migration-version.mjs --desc normalize_safe_legacy_role_defaults` 报三库本地水位 `1.0.252`，远端水位 `1.0.251`，选用 `1.0.253`。旧脚本文件采用原有内容。
- `mvn -o -pl forge-admin-server -am compile -DskipTests` 通过。角色解析、拦截器、低代码、角色范围限制和本机 HTTP 回归共 52 项通过，HTTP 临时端口及内存库随测试进程退出。
- Java 17 下执行 `mvn -o -pl forge-admin-server -am -Pdev,enable-tests -Dtest=DataScopeMigrationImpactSqlTest,FlywayClasspathConfigurationTest -Dsurefire.failIfNoSpecifiedTests=false test`，13 项通过。首轮资源配置测试只启用了 `enable-tests`，YAML 中的 `@profiles.active@` 未过滤，按部署文档补 `dev` Maven profile 后通过。
- 在 H2 的 MySQL、PostgreSQL 和 MSSQLServer 兼容模式中用 Flyway 从基线 `1.0.251` 升至 `1.0.252` 后执行 `1.0.253`，每套准确归一 4 个样本角色。直接重跑更新 0 条，Flyway `validate` 通过，迁移前后影响预演一致。无旧默认编码的初始化夹具通过 252 和 253 两步升级。原生数据库和目标环境迁移仍待部署验证。
- PostgreSQL 和 SQL Server 增量配对、三库版本查重、增量占位符扫描、Mapper 方言检查、文档检查、变更路径空白检查和变更文件质量检查通过。全仓质量检查仍有本轮范围外的 27 项新增、9 项加重和 816 项过期基线记录。
