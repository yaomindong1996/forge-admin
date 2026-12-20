# 租户初始化和用户编辑验证记录

## 2026-12-08

- 已同步 `origin/main`。执行 `mvn -o -pl forge-admin-server -am compile -DskipTests`，启动前编译通过。
- 使用 Java 17、`-Pdev,enable-tests` 和 `-Dsurefire.failIfNoSpecifiedTests=false` 在 Admin 的 Maven reactor 中定向运行 `TenantLifecycleHttpTest`、租户初始化和套餐、字典缓存、角色范围、用户访问和 ORM 隔离回归。51 项通过，其中 3 项为 HTTP 全流程。HTTP 测试使用 H2 MySQL 兼容模式、真实 Controller、Mapper、事务、租户和 API 权限拦截器，以及本地受管字典缓存。测试入口调用生产用户名密码校验和 Sa-Token，验证首次强制改密标志后用测试数据库推进至改密后的会话。
- HTTP 路径覆盖带样例数据的全部六个初始化包、两类管理员登录与切换、用户列表和字典查询、组织新增、用户编辑、主组织角色保存与解除，以及跨组织与租户授权隔离。还覆盖跨工作区查询目标租户的成员及用户类型筛选、旧租户重复补齐、租户停用后拒绝登录、启用和删除成员关系。
- 单独运行 `SysUserRelationCoordinatorTest`，3 项通过。补齐了既有移出租户测试的用户查询响应。本轮后端合计 54 项通过。
- 使用 Node 20.19.0 和 pnpm 10.28.2 执行 `pnpm --ignore-workspace test user-management-store user-management-components useDict auth-bootstrap-recovery quickCreateUtils AiFormItem`。74 项测试通过。改动文件 ESLint 和构建通过，构建输出在临时目录。
- 通过本地 Vite 预览和 ego-browser 实测用户列表中文标签、实际编辑控件回显角色、切换主组织后提交 `mainOrgId=32` 且 `roleIds=null`、组织类型下拉显示「公司」「部门」。预览使用测试响应，接口验证由独立的 HTTP 测试负责。临时前端 PID 21545 和浏览器测试标签已关闭。
- Mapper 方言、文档和 `git diff --check` 检查通过。变更文件质量门禁通过。全量门禁仍报告本次范围外的 57 项新增和 33 项加重问题，未修改基线。
- 原生数据库集群、Redis、验证码和生产环境尚未验证。
