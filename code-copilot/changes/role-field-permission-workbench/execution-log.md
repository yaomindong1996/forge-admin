# 执行日志

- 2026-12-02。`git fetch --no-tags origin` 后本地 `main` 与 `origin/main` 位于 `58511ebaf`。占号工具确认本地与远端的迁移水位为 `1.0.248`，本次使用 `1.0.249`。
- 隔离目录执行 `mvn -B -o -ntp -pl forge-admin-server -am test -Penable-tests -Dtest=RoleFieldPermissionHttpTest,FieldAclSupportTest,FieldPermissionServiceImplTest,DynamicCrudExcelValueAdapterTest,DynamicCrudFieldPermissionExportTest,LowcodeFieldAclTargetProviderTest -Dsurefire.failIfNoSpecifiedTests=false`，47 个模块构建成功，15 个用例通过。Mockito 启动代理参数仅用于本地验证副本。
- HTTP 用例通过本机 Tomcat、Sa-Token 会话和 H2 执行真实控制器、Mapper 与事务。验证角色设置落库后生效、手机号隐藏、数字字段脱敏、保护字段无法写入、多角色冲突取严、沿用默认和租户隔离。H2 的 PostgreSQL 兼容模式执行了 `V1.0.249`，并保留了升级前的授权。
- 低代码测试验证已发布字段目录、运行态字段别名、查询和写入限制。异步导出用例在独立线程恢复提交人角色，读取生成的 XLSX 确认隐藏列已移除、脱敏列为掩码。测试使用模拟任务存储与文件上传。
- 相关前端 ESLint 检查通过。Vitest 的字段权限、审批子表权限、表单布局和导入导出测试共 41 个通过。隔离的字段权限页面预览构建成功。使用 ego-browser 与测试目录数据验证了权限下拉、角色切换、保存回读、放弃未保存设置和低代码字段选择。390px 宽度下无横向溢出。
- Vue 编译器检查通过数据权限页脚本与模板。三库迁移配对、Mapper 方言、文档检查、`git diff --check` 及 `quality-gate.py check --changed-only` 通过。SQL Server 补齐 `V1.0.247` 菜单配套。MySQL、PostgreSQL 与 SQL Server 的真实环境均未执行迁移。
- Admin UI 全量构建受 `main` 的消息模板页面影响，该页面导入了未声明的 `vue-i18n`。全仓质量门禁仍有本次改动范围外的复杂度、重复和过期基线项。
