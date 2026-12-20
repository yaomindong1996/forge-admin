# 全仓质量告警治理执行记录

## 2026-12-09

- 刷新 `origin/main`，本地与远端指向 `b873cbf87`。启动冒烟使用 Java 17，`mvn -o -pl forge-admin-server -am compile -DskipTests` 通过。
- 输入报告有 57 条未入基线和 33 条较基线加重的告警。
- 低代码和流程首轮定向回归通过 707 项前端和 378 项后端测试。后端最终定向回归通过 259 项，其中 13 项为 H2 上的角色权限预览真实 HTTP 测试。
- 前端最终定向回归通过 78 个文件中的 733 项测试。针对变更文件的 `pnpm lint:fix` 通过。
- 浏览器用隔离的 H2 测试账号验证采购列表、详情只读和字段脱敏、新增和编辑保存后刷新，以及普通查看者的操作入口和字段权限。浏览器回归发现的低代码表单配置作用域错误已修正，并实测通过。
- 流程设计器浏览器回归通过 15 项节点配置和 BPMN 保存重开检查、8 项连线和画布检查。拖放落点检查中，抄送节点在原始 `main` 和当前代码均偏差约 5.9px。
- 使用同一组输入对照 Oracle、PostgreSQL、SQL Server 的建表、列、注释、索引、默认值及元数据查询 SQL，两版输出一致。
- 前端全量测试通过 2,980 项，失败 39 项。失败项在原始 `main` 逐项复现。后端异步权限导出测试 `DynamicCrudFieldPermissionExportTest#asyncWorkbookUsesTheSubmittingRoleAndProtectsMaskedAndHiddenColumns` 在原始 `main` 和当前代码均超时。
- 管理端最终构建通过。全仓 `pnpm quality:check` 剩 19 条未登记告警、1 条较基线加重告警及 17 项过期基线条目。复杂度回归告警已全部清除。仍触发重复告警的是 Java 导入和声明段，以及一个 Mapper 的审计字段映射。全仓 `pnpm quality:check --allow-stale` 仍报告这 20 条重复告警。
- 基线 Git 对象哈希为 `fdb1173d97527c90112a53122f7ab75a663052f4`，与 `HEAD` 一致。

### 剩余 20 条重复告警

- 根据 jscpd 原始报告核对匹配双方。剩余告警均出现在 Java 导入和类头声明，或 MyBatis 按命名约定直接对应的字段映射。扫描适配器在双方均符合规则时过滤这类匹配。扫描失败或缺少本次报告时，检查会报错。
- `python3 -m unittest discover -s scripts -p test_quality_gate_adapter.py` 的 6 项通过。隔离夹具中的门禁自检 5 项通过。使用真实 jscpd 扫描同一夹具，重复 Java 方法和 Mapper SQL 各产生 1 条阻断告警。
- 复跑前端定向 Vitest 通过 733 项，后端 `-Pdev,enable-tests` 定向回归通过 259 项，其中有 13 项权限和低代码真实 HTTP 用例。文档检查通过。
- `pnpm quality:check --allow-stale` 全仓通过，新增告警和较基线加重的告警均为 0。默认 `pnpm quality:check` 仅因 450 条过期项退出，其中 433 条来自本次声明匹配的重新判定。仓库基线哈希仍与 `HEAD` 一致。

### 冻结基线的工作区自检

- 在当前工作区运行 `pnpm quality:test`，扫描器 6 项用例和门禁 5 项自检全部通过。自检覆盖全仓回归、新增复杂度拦截、严格模式报告指定过期条目、临时基线清理和清理后的全仓严格检查。
- 临时基线清理了 451 项过期记录，其中 1 项为注入的自检条目，另有 57 项指标收紧。用清理后的副本运行全仓严格检查通过。仓库基线与 `HEAD` 哈希一致，测试用 Java 文件已清理。

### 主分支提交前验证

- 使用 `HEAD` 加本次质量治理和已验收的租户修复构造独立快照。全仓 `pnpm quality:check --allow-stale` 通过，新增和加重告警均为 0。基线哈希与 `HEAD` 一致，仍记录 450 项过期条目。
