# 执行记录

## 编译与接口验证

- Java 17 下执行 `mvn -o -pl forge-admin-server,forge-report-server,forge-app-server,forge-flow/forge-flow-server -am compile -DskipTests -B -ntp`，四个入口及依赖编译通过。
- 使用 `mvn -o -pl forge-admin-server,forge-report-server -am -Pdev,enable-tests -Dtest=DataScopeServiceImplTest,DataScopeInterceptorTest,DynamicDataScopeServiceTest,DataDatasetRowScopeServiceImplTest,SysRoleAccessPolicyTest,SysRoleServiceImplScopedPermissionTest,SysRoleServiceImplBindResourcesTest,BusinessApplicationPermissionServiceTest,DataScopeMigrationImpactSqlTest,RolePermissionPreviewHttpTest,DatasetRoleScopeHttpTest -Dsurefire.failIfNoSpecifiedTests=false test -B -ntp`，81 项通过。16 项 HTTP 回归在本机随机端口执行，数据库为隔离的 H2。
- 普通成员的员工管理按所选财务部查询。列表、详情和 Excel 只返回授权组织的记录，预览显示自定义组织。普通成员提交角色设置和管理员提交跨租户组织均被拒绝。
- 同一角色的 PC 和 H5 使用相同的低代码采购记录范围。页面覆盖为个人数据后，H5 返回本人记录。数据集兼容模式保持历史配置，确认组织后按所选组织和租户查询。按维度模式继续叠加区划限制。组织关联为空时自定义范围无法返回记录。

## 界面验证

- 执行修改路径的 `pnpm lint:fix`、三个相关 Vitest 文件和 `pnpm build`。22 项前端测试通过，生产构建成功。
- 在本机 Vite 夹具中用 ego-browser 操作实际角色授权组件。选择自定义组织后搜索组织，勾选父组织不会自动勾选子组织。保存请求包含选中的组织 ID，重新打开后显示已选数量和默认范围。
- 初版下拉菜单会遮住应用按钮。改为弹窗内可搜索、独立滚动的组织树，复测通过。

## 迁移与质量

- `next-migration-version.mjs` 比对本地及远端水位，使用 `V1.0.254`。MySQL、PostgreSQL 和 SQL Server 配对、版本查重、Mapper 方言和文档检查均通过。
- 三种脚本分别在 H2 兼容模式下验证基线安装、旧库升级、Flyway validate 和二次迁移。生产数据库引擎的升级验收待补。
- `pnpm quality:check` 仍报告工作区已有的 59 项未录入、33 项加重和 30 项过期基线。与上一阶段的完整报告逐项比较，本轮无新增或加重。`git diff --check` 通过。
- 本次工作保留在本地 main。远端已刷新，远端提交与工作区已有编辑的项目规则文件重叠。

## 合并远端 main

- 本地 `main` 从 `4adc3d6da` 快进到 `08330c903`。三个重叠文件按三方结果合并，另外 323 个本地改动路径的内容与合并前一致。
- 租户管理员的共享区划树沿用远端修复。视图使用指定根编码时仍限制在该子树。数据范围拦截器仅对共享区划查询跳过租户条件，业务查询继续要求租户列。
- 保留远端 `V1.0.252`，把本地的租户管理员角色范围修复升为 `V1.0.255`。`V1.0.253` 的历史默认值归一化和 `V1.0.254` 的组织范围迁移保留原版本，三库版本查重与配对检查通过。
- 执行 `mvn -o -pl forge-admin-server,forge-report-server,forge-app-server,forge-flow/forge-flow-server -am -Pdev,enable-tests -Dsurefire.failIfNoSpecifiedTests=false test` 并指定数据范围、角色绑定、数据集、角色预览和迁移回归套件，共 98 项通过。17 项走本机 HTTP，覆盖租户管理员读取共享字典、指定根区划、业务列表租户过滤和缺列拒绝，以及普通成员的 PC、H5、低代码与数据集范围。
- 三种方言在 H2 兼容模式下通过 12 项迁移测试，覆盖基线安装、从远端 `V1.0.252` 升级到 `V1.0.255`、校验及再次执行。原生数据库升级验收待补。
- 前端运行角色授权、菜单工作台和应用权限的四个 Vitest 套件，42 项通过。文档、Mapper 方言和 `git diff --check` 通过。全仓质量门禁与上次回归的存量问题一致。

## 提交前复验

- 在仅包含本次待提交文件的独立副本上执行后端 116 项、前端 94 项测试，全部通过。Flyway 三库配对、Mapper 方言、开源边界和文档检查通过。
- 对比 `08330c903` 的质量报告，提交候选无新增加重项。通过 `pnpm quality:prune` 清理 30 条过期基线并收紧 21 条已改善的指标。
