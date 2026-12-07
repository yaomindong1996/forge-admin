# 2026-12-06 社区版流程设计器回归

以 `origin/main` 的 `58c35820b` 为基线，在社区版主分支验证用户反馈的网关拖放和审批往返连线。左侧节点库声明了网关拖放，但 `placeNode` 拒绝放置这三类节点。双向边可能共用一条路径，拖动直线时末端会丢失，BPMN 往返也没有记录用户编辑的锚点和拐点。

- 用本地 Vite 挂载实际设计器组件，在 Chromium 80% 缩放下原生拖放三种网关，节点中心到松手位置的偏差均小于 2 个 CSS 像素。验证锚点拖线、目标高亮、落线与预览坐标一致、点选连线、重复边拒绝和回线独立选中。将回线目标改接到审批 A 顶部，拖动另一条直线中段，校验四个折点、撤销、重做和 BPMN 重新打开后的连线数据。
- 用 Flowable 8.0.0 的 `BpmnXMLConverter` 开启 XML Schema 校验，解析浏览器导出的 BPMN。识别到三种网关和 7 条顺序流，审批 A 与 B 的两个方向保持正确。验证使用独立样例，没有修改实际流程模型或执行部署。
- 前端 `pnpm lint:fix <本次改动的 Vue 和 JS 文件>` 通过，`pnpm test src/components/flow-designer` 通过 59 个文件、505 项，`pnpm build --outDir <临时目录>` 退出码为 0。
- 后端冒烟 `mvn -o -pl forge-admin-server -am compile -DskipTests -B -q` 通过。
- `git diff --check` 本次范围通过，`python3 scripts/docs-check.py` 通过 12 个受检文件。
- `python3 scripts/quality-gate.py check --changed-only --allow-stale` 通过。全库质量门禁报告 23 项新增、8 项恶化的存量重复指标，均在本次变更之外，另有 811 个过期基线条目。
- 结束浏览器测试空间，停止本轮启动的 Vite 进程（PID 33466，端口 4318）。

## 2026-12-07 全节点和连线回归

以社区版 `main` 的 `58c35820b` 为基线，在 Chromium 中挂载实际设计器组件。使用独立 BPMN 样例和模拟查询数据完成编辑回归。保存操作导出本地 BPMN，未修改业务流程或部署到真实环境。

- 节点配置与 BPMN 往返测试通过 15 项，覆盖 12 类节点。检查发起、结束、审批、抄送、条件、并行、包容、服务任务、脚本任务、子流程、调用活动和高级节点，另外验证催办、任务监听器、节点合并和网关删除。修复取消配置仍改写分支、子流程触发属性重开丢失和删除回路节点生成自环的问题。
- 实操验证节点库 9 类节点原生拖放、移动、撤销和重做。70% 缩放下测试样例的落点偏差最大为 0.01 个 CSS 像素。60% 缩放下锚点拖线能吸附目标，松手后的路径与预览一致。双向边独立选中，支持改接端点、移动线段及拐点、清除连线和在指定分支插入节点。修复拖入时节点跳位置、插入节点覆盖下游和改接后默认分支引用错误的问题。
- 正交路径检查覆盖 224 组近距离和错位锚点，穿过节点卡片的组合从 30 组降到 0。直线、回线、分支和全节点样例通过中间节点避让检查。浏览器导出的三个 BPMN 样例通过 Flowable 8.0.0 BPMN Schema 校验。
- 浏览器实操通过 35 项。宿主拒绝原生 `requestFullscreen` 请求，真实全屏待验证。模拟原生 API 接受请求的组件测试通过，覆盖对整个设计器进入和退出全屏。
- 前端本次改动文件 `pnpm lint:fix` 通过。`pnpm test src/components/flow-designer src/views/flow src/components/business-process-designer` 通过 77 个文件、639 项。`pnpm build --outDir <临时目录>` 通过。
- `mvn -o -pl :forge-plugin-flow -am -Penable-tests -Dtest=FlowModelBpmnPreflightTest,FlowModelDeploymentValidationContractTest -Dsurefire.failIfNoSpecifiedTests=false test -B` 通过 8 项。后续重跑 Admin 全量编译时临时 JDK 的 `lib/jvm.cfg` 缺失。同一基线已在上一轮编译通过，本轮没有修改后端源码。
- `python3 scripts/quality-gate.py check --changed-only --allow-stale` 通过。全库质量门禁报告本次改动外的 23 项新增、8 项恶化指标，以及 811 个过期基线条目。
- `git diff --check` 本次范围通过。`python3 scripts/docs-check.py` 通过 12 个受检文件。
- 结束本轮专用浏览器测试空间，确认临时 Vite 进程（PID 51488）已停止，4318 端口已释放。

## 2026-12-07 分支走线整理

在社区版 `main` 的 `5627c14f9` 上，按截图用 8 个节点和 10 条边构建本地 BPMN 样例。复现了审批卡片叠放、独立支线共用水平段和回退沿主线入场。以同一份旧 BPMN 比较了重开和自动布局结果。

- 调整后，冲突卡片就近让位，原主线保留直行路径。回退使用外侧虚线并与主线错开锚点，条件标签绕开卡片和分支加号。自动布局将前向分支放在汇合点上方，仍可撤销。线性流程沿用原有垂直间距，复制节点后可点击结束点。
- Chromium 通过 5 项截图场景检查和 9 项已有交互回归。覆盖旧图重开、保存与撤销、拖动卡片松手避让、60% 缩放预览与落线拐点一致、端点改接、条件分支插入、节点库拖放、拐点编辑和只读保护。导出的 BPMN 通过 Flowable 8.0.0 Schema 校验，条件、默认出口和去向在重开后保持一致。
- 全部 224 组近距离和错位锚点几何检查通过。前端相关 77 个文件、642 项测试通过，改动文件 `pnpm lint:fix`、`pnpm build --outDir <临时目录>` 和 `git diff --check` 通过。`python3 scripts/docs-check.py` 通过 12 个受检文件。
- `python3 scripts/quality-gate.py check --changed-only --allow-stale` 通过。全库 `pnpm quality:check` 报告本次改动外的 27 项新增、9 项恶化指标，以及 816 个过期基线条目。
- 验证使用真实设计器组件与本地独立流程样例。结束专用浏览器测试空间和临时 Vite 服务，确认 4318 端口释放。
