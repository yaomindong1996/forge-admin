# 执行日志

- 2026-12-02。`git fetch --no-tags origin` 后本地 `main` 与 `origin/main` 位于 `58511ebaf`。占号工具确认本地与远端的迁移水位为 `1.0.248`，本次使用 `1.0.249`。
- 隔离目录执行 `mvn -B -o -ntp -pl forge-admin-server -am test -Penable-tests -Dtest=RoleFieldPermissionHttpTest,FieldAclSupportTest,FieldPermissionServiceImplTest,DynamicCrudExcelValueAdapterTest,DynamicCrudFieldPermissionExportTest,LowcodeFieldAclTargetProviderTest -Dsurefire.failIfNoSpecifiedTests=false`，47 个模块构建成功，15 个用例通过。Mockito 启动代理参数仅用于本地验证副本。
- HTTP 用例通过本机 Tomcat、Sa-Token 会话和 H2 执行真实控制器、Mapper 与事务。验证角色设置落库后生效、手机号隐藏、数字字段脱敏、保护字段无法写入、多角色冲突取严、沿用默认和租户隔离。H2 的 PostgreSQL 兼容模式执行了 `V1.0.249`，并保留了升级前的授权。
- 低代码测试验证已发布字段目录、运行态字段别名、查询和写入限制。异步导出用例在独立线程恢复提交人角色，读取生成的 XLSX 确认隐藏列已移除、脱敏列为掩码。测试使用模拟任务存储与文件上传。
- 相关前端 ESLint 检查通过。Vitest 的字段权限、审批子表权限、表单布局和导入导出测试共 41 个通过。隔离的字段权限页面预览构建成功。使用 ego-browser 与测试目录数据验证了权限下拉、角色切换、保存回读、放弃未保存设置和低代码字段选择。390px 宽度下无横向溢出。
- Vue 编译器检查通过数据权限页脚本与模板。三库迁移配对、Mapper 方言、文档检查、`git diff --check` 及 `quality-gate.py check --changed-only` 通过。SQL Server 补齐 `V1.0.247` 菜单配套。MySQL、PostgreSQL 与 SQL Server 的真实环境均未执行迁移。
- Admin UI 全量构建受 `main` 的消息模板页面影响，该页面导入了未声明的 `vue-i18n`。全仓质量门禁仍有本次改动范围外的复杂度、重复和过期基线项。

## 角色权限工作台滚动和脱敏规则

- 2026-12-02。刷新 Gitee `origin/main` 后与本地 `58d972906` 一致。迁移占号工具确认使用 `V1.0.250`。
- 使用实际数据权限页和系统页布局，在临时 Vite 环境接入 34 个角色和 56 个字段的测试数据。修复前页签外层裁掉了撑高的内容，两侧的 `scrollHeight` 等于 `clientHeight`。调整页签与面板高度后，在 1200×650 视口实测两侧单独滚到底部，表头和保存栏可见。390×650 视口下两侧列表可滚动、页面无横向溢出、保存栏可见。
- 使用 ego-browser 验证选手机号脱敏、勾选姓名和工号批量设置自定义掩码、取消草稿、保存回读、切换角色、恢复默认草稿及切换页签。隔离预览打包通过，验证结束后关闭了临时浏览器工作区和 4320 预览服务。
- 执行 `mvn -B -o -ntp -pl forge-admin-server -am test -Penable-tests -Dtest=RoleFieldPermissionHttpTest,FieldAclSupportTest,FieldPermissionServiceImplTest,DynamicCrudExcelValueAdapterTest,DynamicCrudFieldPermissionExportTest,LowcodeFieldAclTargetProviderTest -Dsurefire.failIfNoSpecifiedTests=false`，后端构建成功，16 个用例通过。真实 HTTP 测试验证不同角色各自的掩码、冲突时使用整段星号、自定义掩码不能为空以及 V1.0.249 存量规则。H2 PostgreSQL 兼容模式执行 V1.0.250。
- 相关前端 ESLint 检查通过，共用页保留已有的模板缩进。Vitest 字段权限、审批子表、导入导出和角色权限导航共 38 个用例通过。变更范围质量门禁、迁移配对、Mapper 方言和 `git diff --check` 通过。
- Admin UI 全量构建仍受消息模板导入未声明的 `vue-i18n` 阻塞。全仓质量门禁结果与上次相同。真实数据库环境没有执行本次迁移。

## 2026-12-03 部署准备

- 从社区版 `main` 发布 Admin 后端和管理端 UI，发行版本保持 `1.2.1`，更新日志归入 Unreleased。恢复公告、消息模板的原有中文文案，以处理源分支未加载 `vue-i18n` 导致的构建失败。
- 现网管理端静态目录位于原前端服务器，`/forge-api/` 代理至 Ubuntu-1 的社区 Admin。以实测路由、服务和数据库结果作为部署依据。
- Admin UI 生产构建和 Admin JAR 的 `mvn -B -o -ntp -Pprod -pl forge-admin-server -am package -DskipTests` 通过。按 ESLint 校正数据权限共用页的模板缩进，`git diff --ignore-all-space` 无逻辑差异。
- 只读核对生产 MySQL 的 `forge_schema_history`。已执行的 248 条迁移与 JAR 内版本及校验和全部一致，待执行项只有 `V1.0.250`。

## 2026-12-03 生产部署

- 生产 Admin 后端与管理端 UI 均使用源码提交 `ae103943e`，版本 `1.2.1`。已校验上传 JAR 和静态包的 SHA-256。按范围执行 ESLint 修复和复查，Vitest 四个相关测试文件的 38 项用例全部通过。
- 切换 Admin 前已用 `mysqldump --single-transaction` 备份 `sys_role_field_permission` 和 `forge_schema_history`，并验证压缩包完整。额外的全库快照遇到 SQL 1412 退出。生产 MySQL 只读检查确认 `V1.0.250` 执行成功，`mask_rule` 和 `mask_pattern` 均为可空列。
- 新容器继续使用 API-only 启动方式，运行用户为 UID 10001。非 root 绘图、后端健康检查和真实 PNG 验证码通过，启动后重启次数为 0。
- 管理端静态目录原子切换并保留上一版。公网版本信息、入口 HTML 及 51 个资源与本次构建一致，Admin 公开登录配置直连和代理返回业务码 200。
- 普通账号仅绑定一个验收角色。通过生产低代码 `test` 页的真实列表和详情接口核对同一条临时记录，文本隐藏字段未返回，数字字段按角色自定义规则脱敏，响应中均无原值。按记录 ID 导出并读取 XLSX，确认只有该条记录、隐藏列已移除、脱敏值与配置一致。已注销验收会话，清理临时记录、字段规则、账号和角色。

## 2026-12-03 登录凭证修复

- 普通角色生产验收定位到登录接口颁发令牌后，后续请求返回业务码 401。管理端发送 `Authorization: Bearer`，数据库中的会话请求头名称当时为 `Authorization1`。
- 已单独备份生产 `security` 配置。通过配置中心保存标准请求头并刷新运行态。新签发的标准请求头会话读取用户信息与菜单均返回业务码 200。旧请求头签发的会话需重新登录。
- 后端启动和配置刷新使用同一个标准请求头，保留已保存的会话时长等选项。安全配置页将请求头与方案合并为一个只读字段。版本保持 `1.2.1`，无新增数据库迁移。
- 提交 `4292f6c63` 的 Admin JAR 和 UI 生产构建通过。Maven `test -Penable-tests` 的认证、会话、字段权限回归共 20 项通过，Vitest 登录路由和加密配置测试 14 项通过。新增回归覆盖旧配置和加载失败时的标准请求头。变更范围质量门禁通过，全仓检查仍有既有问题。
- Admin UI `4292f6c63` 已上线。公网入口和 51 个静态资源与构建一致。使用普通账号在生产浏览器正常登录，用户信息、菜单及受控 `test` 页面均加载成功，刷新后保持登录。已退出并清理临时账号和角色。
- 生产 Admin 后端仍运行 `ae103943e`，标准请求头通过生产配置回写和刷新生效。新 JAR 已在 Ubuntu-1 私有目录通过 SHA-256 校验，249 条 MySQL 迁移均与生产历史一致。后端切换和切换后的普通账号复验交由维护者执行。

## 2026-12-04 角色授权入口联动

- 角色管理与用户管理共用角色授权工作台。选定业务页面后，可以切换功能权限、数据范围和字段权限。字段表格、批量操作、脱敏选择和角色规则继续使用原有组件与接口。代码页面按已声明的菜单组件关联，低代码页面按 PC 或 H5 的运行配置编码关联。
- 数据范围接入记录可以跳转到角色管理并保留业务定位。独立字段权限页可打开当前角色及对象的授权工作台。保存时提交有改动的权限项，部分失败时保留待保存项及成功反馈。
- `mvn -B -o -ntp -pl forge-admin-server -am compile -DskipTests` 成功。使用 `test -Penable-tests` 运行 `RoleFieldPermissionHttpTest`、`LowcodeFieldAclTargetProviderTest`、`DataScopeServiceImplTest`，共 9 项通过，其中角色字段权限 HTTP 测试使用隔离 H2 数据库。
- 使用 Node 20 的本地依赖执行 `npm run lint:fix`，角色授权相关文件通过。`npm run test` 的角色导航、应用授权、用户管理和数据范围状态共 38 项通过。`npm run build` 的 Admin UI 全量构建通过。
- 使用 ego-browser 打开本机 `127.0.0.1:4326` 的实际工作台组件，验证三个权限页签共用业务上下文、字段脱敏保存回读、功能授权失败后重试、切换业务的草稿提醒和未接入状态。还验证了 H5 运行页对象、28 行字段列表独立滚动、流程监控数据范围定位和保存栏可见。可点击预览使用示例接口及浏览器存储。
- `git diff --check` 和 `python3 scripts/quality-gate.py check --changed-only --allow-stale` 通过。全仓质量门禁仍报告其它模块的既有问题和过期基线条目。本轮构建和联调在本机进行。

## 2026-12-04 角色授权界面可读性

- 本地 `main` 快进到 `origin/main` 的 `821c0bd11` 后修改 Admin UI。客户端页签按名称宽度排布，窄屏可以横向滚动和使用键盘切换。业务目录支持在原层级展开和搜索，顶层隐藏页面归入「隐藏入口」，原有资源 ID 保留。点击页面查看权限，打开「勾选授权」后修改授权。
- 使用内置 ImageGen 生成浅蓝灰透明插画，主题分别为角色身份牌与盾牌、目录树与放大镜、字段表与盾牌。三个 360×240 PNG 存在 `forge-admin-ui/src/assets/illustrations/authorization/`，用于角色为空、菜单搜索或列表为空、字段权限待接入的状态。
- 本地预览使用实际角色授权组件和示例接口。通过 ego-browser 在 1360×870 测试 PC端、报表系统、APP端和移动端的布局与切换，核对多级目录、隐藏入口、输入搜索时保持右侧上下文、回车定位、勾选半授权页面并保存回读。报表和字段权限空状态图片加载成功。
- 在 360×780 验证页签可滑到末尾，左侧目录和右侧配置区可独立滚动。修复窄屏隐藏编码列时挤掉权限列的问题，实际滚动到手机号并打开权限下拉，底部保存栏可见。
- 按变更范围执行 `npm run lint:fix`。角色菜单树、应用授权、用户管理、应用数据范围和字段权限的 Vitest 共 40 项通过，`npm run build` 的 Admin UI 全量构建通过。变更范围质量门禁通过，全仓质量门禁报告其他模块的复杂度、重复代码和过期基线项。浏览器保存测试使用本地示例数据。

## 2026-12-05 角色授权提交前复验

- Gitee 的 `main` 和本地分支均在菜单管理提交 `2fa52876a`。在该版本的临时副本叠加角色授权文件及三个插画。Node v20.19.0 下对变更文件运行 `npm run lint:fix`，校验后的源码与工作区一致。
- `npm run test -- src/views/system/__tests__/role-permission-navigation.spec.js src/views/system/__tests__/system-management-ui-contract.spec.js src/views/app-center/__tests__/role-permission-settings.spec.js src/views/system/__tests__/user-management-store.spec.js src/views/app-center/__tests__/application-data-scope-adapter-modal.spec.js src/utils/__tests__/field-permissions.spec.js` 共 45 项通过。
- `npm run build -- --outDir /private/tmp/forge-role-commit.ftuA48/dist` 通过，耗时 57.31 秒。角色操作的编辑、组织、授权和删除图标选择器均已编入 CSS。
- 在本机 `127.0.0.1:4327` 的示例预览核对四个客户端页签和隐藏入口。点击「勾选授权」后显示对应选框，搜索无结果时插画正常加载。预览保留供复查，验证未写入实际租户数据。
- `git diff --check` 在提交范围内通过。`python3 scripts/quality-gate.py check --changed-only --allow-stale` 通过。全仓质量检查仍报告角色文件之外的历史问题及过期基线条目。
