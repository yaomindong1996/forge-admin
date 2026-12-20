# 执行记录

## 2026-12-05

- 开发基于 `main` 的 `993225f64`，与已刷新的 `origin/main` 一致。读取仓库规范以及业务模块、资源权限、数据范围和 Flyway Skill。
- 在角色授权工作台接入成员与组织选择。预览读取已保存的权限，复用登录角色加载、客户端资源、API 权限和运行时数据及字段权限判定。员工管理登记列表、详情、导出；其他页面在登记前展示入口权限。
- 员工列表、详情和导出使用 `EmployeeMapper.selectScoped`。迁移 `V1.0.251` 登记共用数据范围及导出权限。导出复用字段隐藏与脱敏，单次最多 10,000 条。

### 验证结果

- 后端 `mvn -B -o -ntp -pl forge-admin-server -am test -Penable-tests -Dtest=RolePermissionPreviewHttpTest,RoleFieldPermissionHttpTest,FieldPermissionServiceImplTest,DataScopeServiceImplTest,DataScopeInterceptorTest,SysResourceServiceImplFeatureGateTest -Dsurefire.failIfNoSpecifiedTests=false`。共 28 项通过，其中 5 项为 HTTP 集成测试。
- 普通角色在研发部处理测试账号和员工样本。预览、HTTP 列表和详情、实际生成的 Excel 均验证本部门数据范围。只返回 `EMP-001`，手机号显示 `139****0000`，响应省略邮箱字段，Excel 省略邮箱列。其他部门和租户的记录不出现在导出中，也不能通过详情查询读取。未授予导出的角色在预览和员工页面能力查询中均受限，直接调用导出返回 403。普通账号无法调用管理员预览接口，越租户及错误组织选择被拒绝。
- 浏览器运行实际角色授权 Vue 组件，成员查询及预览接隔离 HTTP 服务。点击「生效预览」并选择普通成员，页面显示研发部数据范围、三项操作权限及手机号脱敏、邮箱隐藏。检查了 390 × 760 窄窗口的滚动和横向边界，验证结束后关闭两个临时服务。
- 前端对改动文件执行 `npm run lint:fix -- <文件>` 通过。`npm run test --` 的角色权限导航、角色授权设置、字段权限及 CRUD 导出四组测试共 37 项通过。`npm run build -- --outDir /private/tmp/forge-role-effective-preview-final-dist` 成功。
- PostgreSQL 和 SQL Server 的迁移配对检查均通过。三个迁移文件分别在 H2 的 MySQL、PostgreSQL、MSSQLServer 兼容模式执行两次，新增资源与查询配置无重复。此次数据库验收为隔离兼容测试。
- `python3 scripts/docs-check.py`、本次文件的 `git diff --check` 和 `python3 scripts/quality-gate.py check --changed-only --allow-stale` 通过。全仓 `npm run quality:check` 报告改动范围外的 23 项新增、8 项加重和 811 项过期基线，基线保持原样。

## 2026-12-05 · 低代码运行页面

- 角色工作台根据挂载路由定位已发布对象。预览沿用运行态的发布快照、操作配置、接口授权和字段权限。移动端使用同一对象权限，并按已有的列表和详情入口解释操作。
- 低代码导出捕获与列表、详情相同的对象模块数据范围。同步查询和异步任务保留本次导出的对象范围，Excel 列判定与预览复用同一套规则。
- 刷新 `origin/main` 验证与本地 `main` 对齐，前阶段的工作区代码和增量迁移继续用于验收。

### 低代码增量验证

- 本地随机端口连接隔离的 H2 数据库。采购登记发布快照开启导出，草稿关闭导出并多一项字段。普通角色默认本组织范围，该业务对象配置仅本人。预览按发布快照显示仅本人、手机号脱敏、采购金额隐藏。
- 使用同一普通账号请求正式 Dynamic CRUD 列表、详情和下载接口。列表、详情与真实 Excel 都只有 `PO-001`，手机号为 `139****0000`，金额字段及列被省略。其他创建人、其他租户及逻辑删除记录均从列表和导出过滤，详情无法读取。
- 只授权列表的普通角色在预览中无详情和导出权限，直接查询详情、导出均返回 403。验证了移动端列表入口、独立新建入口和未发布业务对象的对应说明。
- Maven 使用 `-pl forge-admin-server -am test -Penable-tests -Dsurefire.failIfNoSpecifiedTests=false`。指定 `RolePermissionPreviewHttpTest`、`RoleFieldPermissionHttpTest`、`FieldPermissionServiceImplTest`、`DataScopeServiceImplTest`、`DataScopeInterceptorTest`、`DynamicDataScopeServiceTest`、`DynamicCrudFieldPermissionExportTest`、`DynamicCrudServiceChildListTest`、`LowcodeFieldAclTargetProviderTest` 和 `SysResourceServiceImplFeatureGateTest`，共 43 项通过。HTTP 套件关闭了两个临时 Tomcat 实例和 H2 数据库。
- 角色权限导航、授权设置、字段权限、CRUD 导出 37 项前端回归通过。移动端运行时协议测试 2 项通过。`docs-check.py`、改动范围的 `git diff --check` 及 `python3 scripts/quality-gate.py check --changed-only --allow-stale` 均通过。全仓质量门禁仍报告改动范围外的历史项。

## 2026-12-05 · 应用门户

- 预览使用已发布门户快照、会话权限码、接口资源授权、应用可见范围与页面树过滤。按所选成员和组织投影，使用独立于正常运行缓存的读取路径。门户缓存按组织和有效授权区分同一账号的运行页面。
- 应用门户发布页中的原生 CRUD 和表单按业务区块展示。区块引用要求与同一发布应用包含的对象匹配。验证了独立列表、容器内列表和录入表单。
- HTTP 验收使用普通成员访问正式门户运行接口，检查了可达的采购概览、未授权页面的过滤、门户访问权限错误码 403 和应用可见范围受限提示。对照角色工作台中三块区块的权限，采购登记可以导出、采购查询关闭了导出、录入采购单显示表单说明。
- 相关 Maven 用例为上一阶段列表及 `BusinessApplicationRuntimeServiceTest`、`BusinessApplicationPermissionServiceTest`，使用 `-pl forge-admin-server -am test -Penable-tests -Dsurefire.failIfNoSpecifiedTests=false`。66 项通过。覆盖同一账号切组织后门户页面集合变化，员工管理及独立低代码页面的接口和 Excel 回归通过。
- 前端工作台变更文件 ESLint 通过，4 组相关 Vitest 共 37 项通过。前端构建通过，产物位于 `/private/tmp/forge-permission-portal-final-dist`。
- 在隔离环境浏览器打开角色工作台，选择普通成员后切换三块内容。核对手机号脱敏、采购金额隐藏、导出状态及表单提示。390 × 760 窗口下弹窗宽 366，内容可滚动且无横向溢出。临时 Vite 进程 59169、Java 进程 57957 已停止。
- 文档检查、改动范围的差异检查和质量门禁通过。全仓质量门禁仍报告改动范围外的 23 项新增、8 项加重和 811 项过期基线。

## 2026-12-06 · 交付复测

- 使用隔离 H2、普通成员和真实员工管理 Vue 页面复测。发现员工详情直接使用列表数据，单独配置的详情接口权限未执行。员工页面启用 `AiCrudPage` 的详情加载，查看和编辑使用已有的 `POST /employee/getById`。HTTP 测试增加了有列表权限、无详情接口权限的对照角色。
- 角色工作台预览与普通成员实际页面一致。研发部员工列表只显示 `EMP-001`，详情手机号为 `139****0000`、邮箱隐藏。从页面下载并解析 `员工管理.xlsx`，文件仅一条研发部记录，手机号同样脱敏，省略邮箱列。打开编辑表单验证脱敏手机号锁定，姓名可编辑。
- 普通查看者依然能查看员工列表。工作台提示详情接口未授权、导出未授予。浏览器点击详情后显示权限不足并收起表单，员工列表没有导出入口。HTTP 回归验证详情和导出的业务状态码为 403。
- 在角色工作台再次点击采购门户的三个区块。采购登记显示可导出，采购查询显示页面未开启导出，录入采购单显示表单入口说明。低代码独立页面和门户运行接口回归均通过。
- 复跑上一阶段 `mvn -pl forge-admin-server -am test -Penable-tests` 的 12 个测试类，共 66 项通过。员工页面定向 ESLint 通过。`npm test --` 的 8 个前端测试文件共 70 项通过，覆盖角色权限、字段权限、详情读取、导出和门户运行。`npm run build -- --outDir /private/tmp/forge-permission-self-qa.Sl73nM/admin-ui-dist` 构建成功。
- `python3 scripts/docs-check.py`、改动文件的 `git diff --check` 和 `python3 scripts/quality-gate.py check --changed-only --allow-stale` 通过。`npm run quality:check` 仍报告改动范围外的 23 项新增、8 项加重和 811 项过期基线，未修改基线。
- 复测结束后关闭独立浏览器空间和临时前后端服务。

## 2026-12-06 · 运行页续测

- 在隔离 H2 和本机 Vite 中运行实际的独立采购页、采购门户和授权工作台 Vue 页面。以测试会话登录三类普通成员，发布配置、列表、详情、导出和预览走测试后端的正式控制器。
- 单角色仅查看本人记录 `PO-001`。独立采购页和门户登记区块都实点详情并下载 Excel，两个工作簿均只有该记录和脱敏值 `139****0000`，采购金额隐藏。门户查询区块有同样的列表数据，导出入口按区块配置关闭。
- 在工作台把采购门户预览从单角色成员切换到多角色成员。显示两个生效角色，范围由本人更新为研发部。多角色的独立采购页显示两条研发部记录，冲突手机号掩码按既有规则用 `****`，并排除其他租户和逻辑删除记录。
- 只读成员可查询列表。低代码页仍显示“查看详情”和“导出”，点击后实际请求返回业务状态 403，详情收起，未产生下载。门户访问同样受限，页面显示权限提示。入口显示与预览存在交互差异。
- `mvn -B -o -ntp -pl forge-admin-server -am compile -DskipTests` 成功。运行 `mvn -B -o -ntp -pl forge-admin-server -am test -Penable-tests -Dtest=RolePermissionPreviewHttpTest,RoleFieldPermissionHttpTest,BusinessApplicationRuntimeServiceTest,DynamicCrudFieldPermissionExportTest,AsyncExportSecurityContractTest -Dsurefire.failIfNoSpecifiedTests=false`，25 项通过。
- 在 `forge-h5-ui` 运行 `node --test src/api/__tests__/runtime-api-contract.test.js src/utils/__tests__/lowcode-runtime.test.js src/store/modules/__tests__/lowcodeRuntime.test.js src/utils/__tests__/mobile-selector-runtime.test.js`，16 项通过。
- 文档检查、改动范围的差异检查及 `python3 scripts/quality-gate.py check --changed-only --allow-stale` 均通过。
- 浏览器实际下载的样例文件为 `/private/tmp/forge-permission-continuation.RwGScs/{standalone,portal}.xlsx`。独立浏览器空间已关闭，Vite 进程 20821、21010 和 Java 进程 18062、22469 已停止。

## 2026-12-06 · 隐藏未授权操作

- 低代码发布配置返回当前账号对标准详情和导出的权限。运行页与角色预览共用 API 权限判定及导出字段规则。独立页和门户通过同一个 CRUD 组件应用权限，H5 列表按详情权限处理行点击和标准详情按钮。
- 在隔离 H2 环境对照真实接口。只读角色的发布配置与预览均限制详情和导出，直调仍返回业务状态 403。只读角色在浏览器可查看独立页和门户两张表，各显示两条本组织记录，详情和导出入口均隐藏。全部可导出列隐藏时，发布配置和预览均关闭导出。
- 授权账号从独立采购页和门户登记区块实际打开详情并下载 Excel。两份工作簿均只包含 `PO-001` 和脱敏值 `139****0000`，隐藏采购金额列。门户查询区块保持表格可用，导出入口按区块配置关闭。
- `mvn -B -o -ntp -pl forge-admin-server -am compile -DskipTests` 成功。运行 `mvn -B -o -ntp -pl forge-admin-server -am test -Penable-tests -Dtest=RolePermissionPreviewHttpTest,RoleFieldPermissionHttpTest,BusinessApplicationRuntimeServiceTest,DynamicCrudFieldPermissionExportTest,AsyncExportSecurityContractTest,DataScopeServiceImplTest,FieldPermissionServiceImplTest -Dsurefire.failIfNoSpecifiedTests=false`，31 项通过。
- 管理端 `npm test -- AiCrudPage-compat useCrudImportExport runtime-crud-props runtime-crud-page-mode role-permission-navigation role-permission-settings portal-page-runtime-layout` 对应 7 个测试文件，118 项通过，`npm run build` 成功。H5 的低代码、选择器和协议回归 17 项通过，`npm run build:h5` 与 `npm run build:mp-weixin` 成功。
- 定向 `npm run lint:fix` 仍报两个既有拆分文件的 107 个问题。以相同配置对照 HEAD 和本轮文件，未增加诊断。改动范围的质量门禁通过。全仓质量门禁仍有改动范围外的 23 项新增、8 项加重和 811 项过期基线。
- 测试工作簿保存在 `/private/tmp/forge-lowcode-action-qa.0Tn2pm/{standalone,portal}.xlsx`。独立浏览器空间、Vite 进程 22505 和 Java 进程 20271 已关闭。

## 2026-12-06 业务权限与 H5 回归

- 使用 H2 和真实 Spring HTTP 接口对照普通员工角色与只读角色。采购业务页验证列表与详情按钮、关联接口的授权。低代码采购页正常完成新增、编辑、删除，并拒绝对范围外记录的修改和删除。H5 会话验证发布入口和移动展示门户。
- 用浏览器打开角色工作台、实际 PC 采购页和 H5 发布页。授权角色只看到本人记录，手机号脱敏，新增与编辑入口可用。只读角色保留列表，隐藏受限操作。移动展示门户选中移动发布页并显示该成员权限范围内的记录。测试标签与临时服务已关闭。
- `mvn -B -o -ntp -pl forge-admin-server,forge-app-server,forge-flow/forge-flow-server -am test -Penable-tests` 运行权限相关测试共 66 项，包含 13 项 HTTP 用例。审批 HTTP 用例使用隔离流程协作者，另运行实际任务归属、节点策略和启动协调器测试。
- 单独运行 `DynamicCrudFieldPermissionExportTest`，同步与异步导出两项均通过。
- 管理端 Vitest 90 项、H5 Node 测试 48 项通过。管理端、H5 和微信小程序均构建成功。操作权限帮助模块、预览弹窗和组件测试的定向 lint 通过，三个既有 CRUD 文件对照 HEAD 后未增加诊断。文档检查通过。
- `python3 scripts/quality-gate.py check --changed-only --allow-stale` 通过。全仓仍有原有的 23 项新增归类、8 项恶化和 811 项过期基线记录。
