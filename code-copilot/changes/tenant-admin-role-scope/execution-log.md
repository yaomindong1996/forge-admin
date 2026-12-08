# 租户管理员角色数据范围修复

## 2026-12-08

- 新租户引导创建内置 `tenant_admin` 角色时使用 `ALL`，用户保存按目标账号在该租户的成员类型校验。角色改用 `TENANT`，并由增量迁移 `V1.0.252` 修正已有的同类角色。
- `mvn -o -pl forge-admin-server -am compile -DskipTests` 通过。已确认三份增量 SQL 复制到 Admin 编译产物中的对应方言目录。
- `mvn -o -pl :forge-plugin-system -am -Penable-tests -Dtest=TenantBaseDataBootstrapServiceTest,SysUserAssignmentPolicyTest,SysRoleAccessPolicyTest -Dsurefire.failIfNoSpecifiedTests=false test` 通过，17 项测试覆盖角色初始化、租户管理员绑定及普通用户的数据范围上限。使用 Java 17 和 `JAVA_TOOL_OPTIONS=-javaagent:<byte-buddy-agent.jar>`，解决沙箱下 Mockito 无法动态附加的问题。额外探测的既有 `SysUserRelationCoordinatorTest` 删除成员用例因未配置用户查询 Mock 失败，与本次角色修复无关。
- `check-pg-migration-pairs.mjs`、`check-sqlserver-migration-pairs.mjs` 和三库迁移版本查重通过。使用 Flyway 和 H2 的三种兼容模式验证了空表执行、从 `1.0.251` 升级、校验及重复运行。9 条样例中只更新了两个目标角色。原生数据库和真实租户 API 尚未联调。
- `git diff --check`、`python3 scripts/check-mapper-dialect.py`、`python3 scripts/docs-check.py` 和 `python3 scripts/quality-gate.py check --changed-only --allow-stale` 通过。全量 `pnpm quality:check` 仍有 27 项新增、9 项加重和 816 项过期基线，均未涉及本次修改文件。

## 2026-12-08 自建角色配置提示与选择校验

- 角色创建时按操作者校验可设置的范围，用户绑定时按目标账号的用户类型校验。角色新增、编辑和授权工作台标出高权限范围对应的账号类型。用户表单禁选超范围角色，保留已选项的移除操作。从用户表单快捷新增角色时，按目标账号类型限制选项和默认值。
- Node 20.19.0 使用缓存的 pnpm 10.28.2。`pnpm --ignore-workspace test` 定向执行 `user-management-store`、`role-permission-navigation`、`quickCreateUtils` 和 `AiFormItem` 四个套件，64 项通过。同步恢复测试中的 Pinia 初始化和卡片表单字段解析。`pnpm --ignore-workspace build` 输出到临时目录，构建通过。
- 隔离 Vite 预览搭配本地模拟角色字典与响应，在 ego-browser 实测新增角色和工作台的数据范围提示、租户管理员可选和禁选项、切换到普通用户后提示并移除超范围角色，以及快捷新增默认个人数据和可选范围。预览出现 ResizeObserver 提醒，交互断言通过。已停止临时预览，未连接真实租户。
- 角色和用户配置相关文件通过定向 `lint:fix`。共享 `useAiFormItem.js` 有 7 条存量 `no-console` 错误。变更文件质量门禁通过，全量门禁报告与前述结果一致。

## 合并 main 后的迁移版本

- 远端 `V1.0.252__fix_list_sys_region_data_scope.sql` 原样保留。本地仅在隔离库验证过的租户管理员角色修复移到 `V1.0.255__fix_tenant_admin_data_scope.sql`，MySQL、PostgreSQL 和 SQL Server 三套 SQL 内容与改名前一致。后续升级以 `V1.0.255` 为准。
