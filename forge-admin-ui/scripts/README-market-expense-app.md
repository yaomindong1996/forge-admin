# 费用报销模板应用（可导入）

完整低代码样例包，其他人导入后即可使用主子表单、全功能列表、审批办理页与业务流程草稿。

## 包文件

| 文件 | 说明 |
|------|------|
| `src/utils/__tests__/fixtures/market/expense-reimburse.forge-app.json` | 应用调试包 / 应用宝 |
| `src/utils/__tests__/fixtures/market/expense-reimburse.form.json` | 单独表单包（也可只导入表单） |
| 官网（若存在）`forge-website-official-ui/public/market/packages/app/expense-reimburse.forge-app.json` | 市场静态包 |

重新生成：

```bash
node forge-admin-ui/scripts/build-market-expense-app.mjs
```

## 导入步骤

1. 打开 **应用中心** → 选择「导入调试包 / 应用宝」。
2. 上传 `expense-reimburse.forge-app.json`（可勾选导入后自动发布）。
3. 打开应用「费用报销」：
   - **报销中心**：仪表盘 + 快捷入口
   - **报销台账**：全功能列表（搜索 / 编辑 / 批量删除）
   - **发起报销**：主表 + 费用明细子表
   - **审批办理**：列表+表单办理
   - **明细台账**：按费用行查看
4. **业务流程**（应用内）：
   - `提交财务（免流程模型）`：草稿 → 已提交，导入即可点行操作演示
   - `费用报销审批`：完整审批编排；需另建流程模型编码 `market_expense_approval` 并发布后，审批节点才会真正流转

## 包内能力一览

- 业务对象：`expense_claim`（主）+ `expense_claim_line`（明细，DETAIL 关系；明细含 `claimId` 外键表单字段）
- 表单字段：类型 / 金额 / 币种 / 收款方式 / 加急 / 业务状态 / 独立流程状态 `flowStatus` 等
- 能力挂接：`FLOW` → `market_expense_approval`（引导去流程设计器）
- 不包含：真实业务行数据、已发布 Flowable BPMN 图（需环境内创建一次审批流）

## 本地实测（2026-12-16）

在本机 `spring.profiles.active=local` + Admin `:8580` 验证通过：

1. 导入 `expense-reimburse.forge-app.json`：对象×2、页面×5、DDL、两条业务流程均成功（无 warnings）
2. 发布主/明细对象后，动态 CRUD 可新增主表与明细（`claimId` 为 bigint 外键）
3. 发布「提交财务（免流程模型）」后，对草稿单 `start` → 状态变为 `SUBMITTED`，运行结果 `SUCCESS`
4. 「费用报销审批」草稿可导入；真正流转仍需先建流程模型 `market_expense_approval`

平台修复：调试包导入业务流程时，将 schema 内 `processCode` 同步为新建编码，避免 `PROCESS_CODE_MISMATCH` 导致流程还原失败。
