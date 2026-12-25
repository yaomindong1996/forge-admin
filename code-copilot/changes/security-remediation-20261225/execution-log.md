# Forge 整改复核记录

2026-12-25，在「测试」分支核对相对 `8867defd4` 的变更。Trae 中断时留下 16 个文件，Cursor 接续修改。复核覆盖既定整改项的代码、测试和迁移授权结果。未提交、推送或部署。

## 整改范围与验收证据

| 项 | 落地内容 | 核对依据 |
| --- | --- | --- |
| 1 | 动态查询按模型映射排序字段，方向限升降序 | DynamicQueryGeneratorOrderByTest 及关联查询代码 |
| 2 | API 默认拒绝、显式动作权限、按客户端区分对象、强制改密范围、角色预览 | 拦截器、授权服务、对象守卫和权限预览单测，V257 隔离验证 |
| 3 | 临时和已保存连接测试限管理员，后端固定测试语句 | DataConnectionControllerAdminTest、连接校验和表单测试 |
| 4 | 建表操作限管理员和默认数据源，解析建表语句 | SafeCreateTableSqlValidatorTest 和控制器复核 |
| 5 | 登录失败按用户名计数，不选取任意同名用户锁定 | PasswordLoginLockCountingTest、LoginLockServiceImplTest |
| 6 | Excel 导出携带用户、租户和可选数据源上下文，检查任务归属和过期 | AsyncExportSecurityContractTest、AsyncExportServiceImplWiringTest |
| 7 | 会话和低代码渲染清洗，报表文本渲染，停用脚本过滤器 | 前端构建、HTML 相关单测及模板复核 |
| 8 | 文件字节读取沿用下载权限检查 | FileManager 代码和现有回归测试 |
| 9 | 验证码使用安全随机源，累计错误并限制频率 | CaptchaServiceImplTest 与缓存逻辑复核 |
| 10 | 按客户端构造登录参数，不重写全局登录配置 | SystemAuthServiceImpl 代码复核 |
| 11 | 数据集查询做单语句解析，执行连接保持只读 | SqlSafetyValidatorTest、DataQueryExecutorTest |
| 12 | 取消导出水印固定路径调试输出 | ExcelWatermarkWriteHandler 差异 |
| 13 | 开放网关与流程动作缺省关闭 | application.yml，流程动作仍可继承显式启用的配置 |
| 14 | 历史明文客户端密钥读取缺省关闭 | 认证及社交登录配置与回归测试 |
| 15 | 新迁移不引入演示密码，标注生产环境需更换默认值 | V257、Compose 差异，未更改本地示例默认值 |
| 16 | HTML 清洗使用 DOMPurify | 依赖锁文件和 sanitize-html.spec.js |
| 17 | SSO 和社交登录票据使用安全随机源 | 两处票据生成逻辑复核 |

## 首轮退回和复验

首版 V257 将不相关操作一起授权。复验使用 MySQL 8.0.34 独立数据目录，关闭网络监听，通过本地套接字连接。只提取仓库初始化脚本中的 sys_resource、sys_role、sys_role_resource 表定义，应用 V1.0.133 的客户端唯一键变更并构造模拟角色。在新库中直接执行修订后的 V257 SQL 两次，不涉及已有服务或业务库。

| 模拟角色 | 初始关联数 | 首版迁移后 | 修订后第一次 | 修订后第二次 |
| --- | ---: | ---: | ---: | ---: |
| 仅 data:connection:list | 1 | 22 | 3 | 3 |
| 仅 ai:crud:orders | 1 | 22 | 6 | 6 |
| admin | 0 | 21 | 41 | 41 |

列表角色新增两项 GET 查询。订单角色新增五项 CRUD API，具体对象由运行时守卫核对。两者均未新增 Excel 或生成器权限。两次执行后关联数一致。MySQL 复验针对授权 SQL，未执行完整 Flyway 升级链。PostgreSQL 和 SQL Server 仅做脚本静态核对。

还复核了同名用户处理、强制改密、异步线程上下文恢复、可选数据源装配、前端连接表单和报表序号渲染。升级时注意已保存的 JS 过滤器仅能查看或删除。连接表单新建时支持 MySQL、PostgreSQL、SQL Server，已有 Oracle 配置可查看，不代表可继续编辑保存或测试。旧版客户端密钥需在升级前确认迁移状态。

## 验证范围

- JDK 17.0.13 下从 forge-server 执行 `mvn -o -pl forge-admin-server -am compile -DskipTests` 成功。
- 最后一轮扩大回归覆盖 32 个测试类，121 个用例中 120 个通过，1 个错误。首批 117 个用例中 116 个通过。生成器模块报错后，Maven 跳过了依赖它的能力模块。能力模块单独运行时本地旧依赖缺少新守卫，随后与当前生成器一起运行，4 个用例全部通过。统计不重复计入重试。
- 唯一复现的用例错误为 `DynamicCrudRecordQueryExecutorTest.selectByIdForUpdateUsesDialectLockInsteadOfAppendingForUpdate` 第 78 行。单独从未修改的 8867defd4 导出对应源码执行同一测试类，3 个用例中同一条报错。测试替身只配置单参数 buildIdQueryParams，现有实现调用三参数方法。本次未改该类或测试。
- 尝试带 `-am` 运行更大范围的测试时，未改动的 ForgeCacheAspectTest 无法跨包访问 isEmptyCacheValue。以下定向测试未依赖缓存模块的测试编译。没有宣称整仓测试通过。
- Node 20.19.0 下分别在管理端和报表端执行 `pnpm build --outDir <各自的临时输出目录>` 均成功。管理端执行 `pnpm test src/views/data/__tests__/connection-form.spec.js src/utils/__tests__/sanitize-html.spec.js PageWidgetRenderer-html-tag.spec.js`，7 个用例全部通过。Cursor 对本次前端改动文件分批执行 ESLint，未对无关文件批量格式化。
- 执行 `node forge-server/scripts/db/check-pg-migration-pairs.mjs` 和 `node forge-server/scripts/db/check-sqlserver-migration-pairs.mjs` 均通过。
- `git diff --check` 通过。全仓 `pnpm quality:check` 未通过。同一套检查工具在未修改源码上报告 723 条基线外记录和 2 条变差，最终为 722 条和 2 条。对比两次报告，变更文件涉及的 4 条重复块均已存在，首轮新增的 5 个复杂度超标项已消除。未修改基线。
- 未做真实业务库升级、全服务 HTTP 联调或浏览器回归。上线前需在预发布环境验证普通角色菜单与业务路径、存量驱动及过滤器兼容性、租户切换和导出。未登记且无明确授权的接口会默认拒绝。此分支未包含另一副本的 V1.0.256，合并时需核对迁移历史。

### 定向测试复跑

在 forge-server 下使用 JDK 17。可通过以下命令对照复跑，第二条单独运行以免第一条中的既有失败阻止该模块执行。

```bash
mvn -o -pl :forge-starter-auth,:forge-starter-excel,:forge-plugin-system,:forge-plugin-data,:forge-plugin-generator,:forge-starter-file,:forge-starter-social -Penable-tests test -Dsurefire.failIfNoSpecifiedTests=false -fae -Dtest=SaTokenWellKnownPathAllowlistTest,LoginLockServiceImplTest,CaptchaServiceImplTest,ApiAccessEvaluatorTest,ApiPermissionInterceptorTest,LoginSessionRenewalTest,AsyncExportSecurityContractTest,AsyncExportServiceImplWiringTest,FileManagerTest,SocialOAuthLoginServiceTest,ClientServiceImplCredentialTest,PermissionServiceImplExactApiTest,UserLoadServiceImplPasswordLoginTest,UserLoadServiceImplCaptchaTest,PasswordLoginExpirationTest,PasswordLoginLockCountingTest,DataConnectionControllerAdminTest,DataConnectionSecurityValidatorTest,SqlSafetyValidatorTest,DataDatasetRuntimeServiceTest,DataQueryExecutorTest,DynamicQueryGeneratorOrderByTest,SafeCreateTableSqlValidatorTest,DynamicCrudControllerTest,DynamicCrudPermissionGuardTest,DynamicCrudFieldPermissionExportTest,DynamicCrudRepositoryTest,DynamicCrudJoinQueryCompilerTest,DynamicCrudRecordQueryExecutorTest,DynamicCrudServiceChildListTest,DynamicCrudTreeQueryEngineTest
mvn -o -pl :forge-plugin-generator,:forge-plugin-capability-actions -Penable-tests test -Dtest=LowcodeFormCreateChainTest -Dsurefire.failIfNoSpecifiedTests=false
```

## 本次复核的文件

以下按 Git 工作区状态列出，不含本记录。M 表示已修改，?? 表示新增未跟踪。

```text
 M docker-forge-admin/docker-compose.yml
 M forge-admin-ui/package.json
 M forge-admin-ui/pnpm-lock.yaml
 M forge-admin-ui/src/components/lowcode-builder/shared/page-widget-schema.js
 M forge-admin-ui/src/utils/sanitize-html.js
 M forge-admin-ui/src/views/ai/components/agent-chat/chat-markdown.js
 M forge-admin-ui/src/views/ai/session.vue
 M forge-admin-ui/src/views/data/connection-form.js
 M forge-admin-ui/src/views/data/connection.vue
 M forge-report-ui/src/api/http.ts
 M forge-report-ui/src/hooks/useLifeHandler.hook.ts
 M forge-report-ui/src/packages/components/Tables/Tables/TableList/index.vue
 M forge-report-ui/src/packages/components/Tables/Tables/TableScrollBoard/index.vue
 M forge-report-ui/src/utils/utils.ts
 M forge-report-ui/src/views/chart/ContentConfigurations/components/ChartData/components/ChartDataMonacoEditor/index.vue
 M forge-server/forge-admin-server/src/main/resources/application.yml
 M forge-server/forge-framework/forge-plugin-parent/forge-plugin-capability-parent/forge-plugin-capability-actions/src/test/java/com/mdframe/forge/plugin/capability/secureaction/system/LowcodeFormCreateChainTest.java
 M forge-server/forge-framework/forge-plugin-parent/forge-plugin-data/src/main/java/com/mdframe/forge/plugin/data/controller/DataConnectionController.java
 M forge-server/forge-framework/forge-plugin-parent/forge-plugin-data/src/main/java/com/mdframe/forge/plugin/data/dto/DataConnectionTestDTO.java
 M forge-server/forge-framework/forge-plugin-parent/forge-plugin-data/src/main/java/com/mdframe/forge/plugin/data/support/SqlSafetyValidator.java
 M forge-server/forge-framework/forge-plugin-parent/forge-plugin-generator/src/main/java/com/mdframe/forge/plugin/generator/controller/DynamicCrudController.java
 M forge-server/forge-framework/forge-plugin-parent/forge-plugin-generator/src/main/java/com/mdframe/forge/plugin/generator/controller/GenController.java
 M forge-server/forge-framework/forge-plugin-parent/forge-plugin-generator/src/main/java/com/mdframe/forge/plugin/generator/service/CustomQueryService.java
 M forge-server/forge-framework/forge-plugin-parent/forge-plugin-generator/src/main/java/com/mdframe/forge/plugin/generator/service/DynamicCrudRuntimeRelationPlanner.java
 M forge-server/forge-framework/forge-plugin-parent/forge-plugin-generator/src/main/java/com/mdframe/forge/plugin/generator/util/DynamicQueryGenerator.java
 M forge-server/forge-framework/forge-plugin-parent/forge-plugin-generator/src/test/java/com/mdframe/forge/plugin/generator/controller/DynamicCrudControllerTest.java
 M forge-server/forge-framework/forge-plugin-parent/forge-plugin-system/src/main/java/com/mdframe/forge/plugin/system/service/impl/PermissionServiceImpl.java
 M forge-server/forge-framework/forge-plugin-parent/forge-plugin-system/src/main/java/com/mdframe/forge/plugin/system/service/impl/SystemAuthServiceImpl.java
 M forge-server/forge-framework/forge-plugin-parent/forge-plugin-system/src/main/java/com/mdframe/forge/plugin/system/strategy/AbstractAuthStrategy.java
 M forge-server/forge-framework/forge-plugin-parent/forge-plugin-system/src/main/java/com/mdframe/forge/plugin/system/strategy/UsernamePasswordAuthStrategy.java
 M forge-server/forge-framework/forge-plugin-parent/forge-plugin-system/src/main/java/com/mdframe/forge/plugin/system/strategy/UsernamePasswordCaptchaAuthStrategy.java
 M forge-server/forge-framework/forge-starter-parent/forge-starter-auth/src/main/java/com/mdframe/forge/starter/auth/controller/AuthController.java
 M forge-server/forge-framework/forge-starter-parent/forge-starter-auth/src/main/java/com/mdframe/forge/starter/auth/interceptor/ApiPermissionInterceptor.java
 M forge-server/forge-framework/forge-starter-parent/forge-starter-auth/src/main/java/com/mdframe/forge/starter/auth/service/ApiAccessEvaluator.java
 M forge-server/forge-framework/forge-starter-parent/forge-starter-auth/src/main/java/com/mdframe/forge/starter/auth/service/ILoginLockService.java
 M forge-server/forge-framework/forge-starter-parent/forge-starter-auth/src/main/java/com/mdframe/forge/starter/auth/service/IPermissionService.java
 M forge-server/forge-framework/forge-starter-parent/forge-starter-auth/src/main/java/com/mdframe/forge/starter/auth/service/impl/CaptchaServiceImpl.java
 M forge-server/forge-framework/forge-starter-parent/forge-starter-auth/src/main/java/com/mdframe/forge/starter/auth/service/impl/LoginLockServiceImpl.java
 M forge-server/forge-framework/forge-starter-parent/forge-starter-auth/src/main/java/com/mdframe/forge/starter/auth/util/PathMatcher.java
 M forge-server/forge-framework/forge-starter-parent/forge-starter-auth/src/test/java/com/mdframe/forge/starter/auth/service/impl/CaptchaServiceImplTest.java
 M forge-server/forge-framework/forge-starter-parent/forge-starter-core/src/main/java/com/mdframe/forge/starter/core/context/AuthProperties.java
 M forge-server/forge-framework/forge-starter-parent/forge-starter-excel/pom.xml
 M forge-server/forge-framework/forge-starter-parent/forge-starter-excel/src/main/java/com/mdframe/forge/starter/excel/config/ExcelAutoConfiguration.java
 M forge-server/forge-framework/forge-starter-parent/forge-starter-excel/src/main/java/com/mdframe/forge/starter/excel/controller/ExcelEnhancedController.java
 M forge-server/forge-framework/forge-starter-parent/forge-starter-excel/src/main/java/com/mdframe/forge/starter/excel/core/ExcelWatermarkWriteHandler.java
 M forge-server/forge-framework/forge-starter-parent/forge-starter-excel/src/main/java/com/mdframe/forge/starter/excel/model/AsyncExportTask.java
 M forge-server/forge-framework/forge-starter-parent/forge-starter-excel/src/main/java/com/mdframe/forge/starter/excel/service/impl/AsyncExportServiceImpl.java
 M forge-server/forge-framework/forge-starter-parent/forge-starter-excel/src/test/java/com/mdframe/forge/starter/excel/controller/AsyncExportSecurityContractTest.java
 M forge-server/forge-framework/forge-starter-parent/forge-starter-file/src/main/java/com/mdframe/forge/starter/file/core/FileManager.java
 M forge-server/forge-framework/forge-starter-parent/forge-starter-id/src/main/java/com/mdframe/forge/starter/id/controller/IdController.java
 M forge-server/forge-framework/forge-starter-parent/forge-starter-idempotent/src/main/java/com/mdframe/forge/starter/idempotent/controller/IdempotentTokenController.java
 M forge-server/forge-framework/forge-starter-parent/forge-starter-social/src/main/java/com/mdframe/forge/starter/social/context/SocialProperties.java
 M forge-server/forge-framework/forge-starter-parent/forge-starter-social/src/main/java/com/mdframe/forge/starter/social/controller/SocialUserController.java
 M forge-server/forge-framework/forge-starter-parent/forge-starter-social/src/main/java/com/mdframe/forge/starter/social/service/SocialOAuthLoginService.java
 M forge-server/forge-framework/forge-starter-parent/forge-starter-social/src/main/java/com/mdframe/forge/starter/social/service/SocialOAuthStateService.java
 M forge-server/forge-framework/forge-starter-parent/forge-starter-social/src/test/java/com/mdframe/forge/starter/social/service/SocialOAuthLoginServiceTest.java
?? forge-server/db/mysql/migration/V1.0.257__register_sensitive_api_permissions.sql
?? forge-server/db/postgresql/migration/V1.0.257__register_sensitive_api_permissions.sql
?? forge-server/db/sqlserver/migration/V1.0.257__register_sensitive_api_permissions.sql
?? forge-server/forge-framework/forge-plugin-parent/forge-plugin-data/src/main/java/com/mdframe/forge/plugin/data/support/DataConnectionSecurityValidator.java
?? forge-server/forge-framework/forge-plugin-parent/forge-plugin-data/src/test/java/com/mdframe/forge/plugin/data/controller/DataConnectionControllerAdminTest.java
?? forge-server/forge-framework/forge-plugin-parent/forge-plugin-data/src/test/java/com/mdframe/forge/plugin/data/support/DataConnectionSecurityValidatorTest.java
?? forge-server/forge-framework/forge-plugin-parent/forge-plugin-data/src/test/java/com/mdframe/forge/plugin/data/support/SqlSafetyValidatorTest.java
?? forge-server/forge-framework/forge-plugin-parent/forge-plugin-generator/src/main/java/com/mdframe/forge/plugin/generator/support/DynamicCrudPermissionGuard.java
?? forge-server/forge-framework/forge-plugin-parent/forge-plugin-generator/src/main/java/com/mdframe/forge/plugin/generator/util/SafeCreateTableSqlValidator.java
?? forge-server/forge-framework/forge-plugin-parent/forge-plugin-generator/src/test/java/com/mdframe/forge/plugin/generator/support/DynamicCrudPermissionGuardTest.java
?? forge-server/forge-framework/forge-plugin-parent/forge-plugin-generator/src/test/java/com/mdframe/forge/plugin/generator/util/DynamicQueryGeneratorOrderByTest.java
?? forge-server/forge-framework/forge-plugin-parent/forge-plugin-generator/src/test/java/com/mdframe/forge/plugin/generator/util/SafeCreateTableSqlValidatorTest.java
?? forge-server/forge-framework/forge-plugin-parent/forge-plugin-system/src/test/java/com/mdframe/forge/plugin/system/service/impl/PermissionServiceImplExactApiTest.java
?? forge-server/forge-framework/forge-plugin-parent/forge-plugin-system/src/test/java/com/mdframe/forge/plugin/system/strategy/PasswordLoginLockCountingTest.java
?? forge-server/forge-framework/forge-starter-parent/forge-starter-auth/src/test/java/com/mdframe/forge/starter/auth/interceptor/ApiPermissionInterceptorTest.java
?? forge-server/forge-framework/forge-starter-parent/forge-starter-auth/src/test/java/com/mdframe/forge/starter/auth/service/ApiAccessEvaluatorTest.java
?? forge-server/forge-framework/forge-starter-parent/forge-starter-auth/src/test/java/com/mdframe/forge/starter/auth/service/impl/LoginLockServiceImplTest.java
?? forge-server/forge-framework/forge-starter-parent/forge-starter-excel/src/test/java/com/mdframe/forge/starter/excel/service/impl/AsyncExportServiceImplWiringTest.java
```

## 隔离环境 HTTP 与浏览器回归

2026-12-25 在当前未提交工作区启动独立回环环境，使用 JDK 17.0.13 和 Node 20.19.0。未切分支、提交、推送，未改产品源码，未动 8580/3000 上的另一副本，也未连接真实业务库。初始化按仓库 `init-db.sh` 和 Flyway 执行，迁移包含 V1.0.257。外部通知和第三方调用未启用。账号只使用隔离库种子管理员和合成普通用户 `regstaff`，通过正常登录；凭据、会话和验证码未写入本记录。

| 服务 | 地址 | PID | 日志 |
| --- | --- | ---: | --- |
| MySQL 8.0.34 | 127.0.0.1:13306，库 `forge_admin` | 54895 | `/tmp/forge-reg-ce146e/logs/mysqld.log` |
| Redis 7.2.6 | 127.0.0.1:16379 | 83335 | `/tmp/forge-reg-ce146e/logs/redis.log` |
| 管理后端 | http://127.0.0.1:18580 | 51304 | Orca 终端 `isolated-admin-18580` |
| 报表后端 | http://127.0.0.1:18581 | 51292 | Orca 终端 `isolated-report-18581` |
| 管理前端 | http://127.0.0.1:13000 | 51303 | Orca 终端 `isolated-admin-ui-13000` |
| 报表前端 | http://127.0.0.1:13021/forge-report | 51316 | Orca 终端 `isolated-report-ui-13021` |

管理前端代理响应头 `x-real-url` 为 `http://127.0.0.1:18580/auth/loginConfig`。报表前端 `/forge-report-api` 指向 `http://127.0.0.1:18581`。配置只放在 `/tmp/forge-reg-ce146e/conf`，仓库内未写 `application-dev.yml`。停止本套环境执行 `/tmp/forge-reg-ce146e/stop-isolated.sh`。该脚本只处理上表端口和本机数据目录，不处理 8580/3000。

### 预期与实测

| 路径 | 预期 | 实测 |
| --- | --- | --- |
| 管理员登录与当前用户 | 正常登录后返回管理员 | HTTP 200，业务码 200，用户 `admin`，用户类型 0。浏览器选择默认租户后进入 `/home`，标题显示超级管理员，页面出现“登录成功”。 |
| 管理员菜单与权限 | 管理菜单和全量权限 | HTTP 菜单 14 项，含工作台、应用中心、流程中心、数据与报表、平台管理。权限为 `*` 和 `*:*:*`。浏览器主导航与之一致。 |
| 普通用户登录与菜单 | 普通角色菜单少于管理员 | HTTP 200，用户 `regstaff`，类型 2，菜单 6 项：工作台、应用中心、流程中心、平台管理、旧低代码配置、个人中心。浏览器主导航只有前四项可见入口，没有数据与报表、插件中心、开放平台。 |
| 用户列表 | 管理员可见隔离库用户，普通用户受数据范围限制 | 管理员 HTTP 共 9 条。浏览器用户页渲染 `@admin` 和 `@regstaff`，手机号已脱敏，分页为“共9条”。普通用户 HTTP 和浏览器均为 2 条。 |
| 数据连接列表 | 管理员看到合成连接且密码不回显，普通用户拒绝 | 管理员 HTTP 共 1 条，名称“回归隔离库”，密码字段为空。浏览器显示 MySQL、`127.0.0.1:13306`、账号 `regconn`、状态启用。普通用户 HTTP 业务码 403，浏览器进入 `/403`。 |
| 动态 CRUD 合法排序 | 管理员按主键升降序返回相反顺序 | 管理员 HTTP 升序 id 为 8、10、11、12、16，降序为 16、12、11、10、8，共 5 条。浏览器客户页渲染对应客户编码。普通用户 HTTP 403，文案“无权访问该动态业务对象”，浏览器运行态页显示权限不足。 |
| 导出到下载 | 管理员导出得到表格文件 | HTTP 同步导出 5260 字节，异步导出下载 5261 字节，文件头均为 ZIP/xlsx。浏览器在用户页“更多 → 导出用户”下载 `用户列表_20261225.xlsx`，5342 字节，文件头相同。 |
| 报表渲染 | 报表服务登录、项目列表和预览画布 | 报表登录配置 HTTP 200。管理员项目分页共 31 条。浏览器项目页显示“共 31 个项目”。租户 1 项目 `2055186998905298946` 预览标题为“预览-电商销售数据监控大屏”，页面渲染销售额、订单量和柱状图、折线图，截图为 `/tmp/forge-reg-ce146e/evidence/report-preview-tenant1.png`。 |

首次动态 CRUD 返回“运行数据源不存在: default”。官方初始化脚本创建 `gen_datasource` 但未插入默认行，随后用隔离库登记 code 为 `default` 的数据源后排序通过。这是初始化数据缺口，未改产品代码。普通用户最初只有 `sys_user_role`，菜单为空；产品实际读取 `sys_user_org_role`，补上组织角色绑定后菜单和权限出现。

### 浏览器控制台与未覆盖项

管理端 Vite 记录了这些浏览器侧信息：

- `/api/config/crypto/runtime` 返回 404，前端先保持加解密默认开启，随后密钥交换成功。密钥未就绪的一瞬间，字典请求被记为“响应无效”；用户列表随后正常显示状态文字。
- 首页流程接口代理到 `127.0.0.1:18081` 被拒绝。本次没有启动独立流程服务，待办统计和待办列表未覆盖。
- 普通用户首页还收到公告、水印、客户端列表、消息业务类型的业务码 403。这些接口不在该普通角色授权内，页面主体仍完成渲染。

未覆盖：流程服务联调、连接“测试连接”按钮、报表编辑器保存、租户切换后的全套页面、外部通知。租户 0 的报表项目详情按租户过滤返回空数据，改用租户 1 项目完成预览。8580 仍由 PID 66409 监听，3000 仍由 PID 66433 监听。

脱敏证据目录：`/tmp/forge-reg-ce146e/evidence/`。其中 `http-recheck.json` 是本轮最终 HTTP 摘要，浏览器页面摘要和报表截图也在该目录。本轮没有发现需要就地修复的功能回归。
