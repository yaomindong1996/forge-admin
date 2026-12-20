# 数据范围兜底与配置校验

## 2026-12-08

- 普通用户没有角色范围时使用角色字典的个人数据编码。默认范围按用户类型收敛，历史租户编码 `6` 按本租户数据校验。旧自定义组织只从提供当前范围的角色读取。
- 已启用的查询缺少对应过滤字段或身份值时返回空集。原查询和范围条件分别分组后连接，防止原有 `OR` 跳过范围条件。显式配置的经手记录规则仍按已授权参与人匹配。
- 角色默认范围检查覆盖直接及组织角色绑定。接入配置要求至少一项过滤条件，前后端校验一致。角色表单和工作台写清默认值与页面覆盖的关系。
- Git `08d2666d6` 明确移除了页面覆盖的已绑定成员限制，`SysRoleServiceImplScopedPermissionTest` 锁定了该能力。保持现有页面例外、多角色合并和省级区划语义，存量编码与表数据保留。
- Java 17 下执行 `mvn -o -pl :forge-plugin-system,:forge-plugin-generator -am -Penable-tests -Dtest=DataScopeServiceImplTest,DataScopeFailClosedTest,DataScopeFlowRelatedVisibilityTest,DataScopeInterceptorTest,SysDataScopeConfigControllerTest,SysRoleMapperXmlContractTest,SysRoleAccessPolicyTest,SysUserAssignmentPolicyTest,SysRoleServiceImplScopedPermissionTest,DynamicDataScopeServiceTest -Dsurefire.failIfNoSpecifiedTests=false test`，43 项通过。包括 MockMvc 接入规则校验、H2 对真实角色 Mapper SQL 的验证、低代码运行范围与既有页面例外。Mockito 使用本地缓存的 Byte Buddy Java Agent。
- `mvn -o -pl forge-admin-server -am -Penable-tests -Dtest=RolePermissionPreviewHttpTest -Dsurefire.failIfNoSpecifiedTests=false test` 通过，10 项本地 HTTP 回归。以 H2 夹具和本地随机端口验证，自动密钥文件指定到临时目录，解决首轮沙箱写入问题，未连接业务数据库。
- Node 20.19.0 和 pnpm 10.28.2。`pnpm --ignore-workspace test` 跑用户角色、角色导航、状态切换和快捷新增四套用例，54 项通过。`pnpm --ignore-workspace build` 通过。对本轮前端变更执行 ESLint 自动修复预检通过。隔离浏览器验证角色分类提示和订单页覆盖选项，选择页面范围后角色默认仍显示个人数据。
- 变更文件质量门禁及 Mapper 方言检查通过。全量质量门禁仍报告 27 项新增、9 项加重和 816 项过期基线，基线保留。全仓 `git diff --check` 报当前工作区已有的 `preferences.md` 尾空行，相关前后端路径的检查通过。
