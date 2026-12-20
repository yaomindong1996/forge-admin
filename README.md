<center><img src="images/banner.png" width="800"></center>

<h1 align="center">Forge Admin — AI 原生 & Agent-Ready 企业级开发底座</h1>

<p align="center">
  <b>基于 Spring Boot 4 + Vue 3.5 + Naive UI 的微内核插件化中后台与低代码数据应用平台</b><br>
  ✨ 内置 <b>AI 智能体引擎</b> · <b>自然语言生成大屏 / BPMN 流程 / 业务应用</b> · <b>13+ 企业级 AI 编程 Skills 护栏</b>
</p>

<p align="center">
  <a href="https://gitee.com/ForgeLab/forge-admin/stargazers"><img src="https://gitee.com/ForgeLab/forge-admin/badge/star.svg?theme=gvp" alt="Gitee stars"></a>
  <a href="https://gitee.com/ForgeLab/forge-admin/members"><img src="https://gitee.com/ForgeLab/forge-admin/badge/fork.svg?theme=gvp" alt="Gitee forks"></a>
  <img src="https://img.shields.io/badge/License-Apache%202.0-blue.svg" alt="License">
  <img src="https://img.shields.io/badge/Spring%20Boot-4.1-brightgreen.svg" alt="Spring Boot 4.1">
  <img src="https://img.shields.io/badge/Vue-3.5-42b883.svg" alt="Vue 3.5">
  <img src="https://img.shields.io/badge/Flowable-8.0-orange.svg" alt="Flowable 8.0">
  <img src="https://img.shields.io/badge/Agent%20Skills-13%2B%20Built--in-purple.svg" alt="Agent-Ready">
  <img src="https://img.shields.io/badge/DB-MySQL%20%7C%20PG%20%7C%20MSSQL-informational.svg" alt="Multi-DB">
</p>

<p align="center">
  <a href="http://www.dlforgelab.com/"><b>🌐 官方网站</b></a> ·
  <a href="#-在线演示"><b>📺 在线演示</b></a> ·
  <a href="#-为什么选择-forge-admin"><b>🔥 核心差异</b></a> ·
  <a href="#-agent-readyAI-编程护栏体系"><b>🤖 Agent Skills</b></a> ·
  <a href="#-ai-数据可视化大屏"><b>📊 AI 大屏</b></a> ·
  <a href="#-快速开始"><b>🚀 5 分钟上手</b></a> ·
  <a href="CHANGELOG.md"><b>📝 更新日志</b></a>
</p>

> 💡 **开源不易，如果你觉得 Forge Admin 的架构设计、AI 大屏或内置的 `.agents/skills` 对你有启发，请点击右上角 ⭐ Star 支持我们！**  
> 点亮 Star 后可添加文末作者微信，备注 `Star` 加入技术交流群，交流 **微内核插件开发** 与 **AI Agent 企业级落地实战**。

---

## 📺 在线演示

> **提示**：官网与在线演示环境分离部署，可直接点击下方链接免安装体验全套功能：

| 终端入口 | 访问地址 | 默认体验账号 | 核心看点 |
|------|------|------|------|
| **🏠 产品官网** | [http://www.dlforgelab.com/](http://www.dlforgelab.com/) | 免登录 | 产品矩阵、架构特性与全景介绍 |
| **💻 后台管理端 (PC)** | [http://www.dlforgelab.com:8084/forge/login](http://www.dlforgelab.com:8084/forge/login) | `admin` / `123456` | RBAC、多租户、低代码中心、AI 智能体、BPMN 流程 |
| **📊 AI 大屏设计器** | [http://www.dlforgelab.com:8084/forge-report/](http://www.dlforgelab.com:8084/forge-report/) | `admin` / `123456` | 自然语言生成驾驶舱、画布拖拽、动态数据池 |
| **📱 移动端 H5** | [http://www.dlforgelab.com:8084/forge-h5/](http://www.dlforgelab.com:8084/forge-h5/) | `h5_admin` / `123456` | 移动审批闭环、待办提醒、站内信、租户切换 |
| **📖 在线文档站** | [http://www.dlforgelab.com:8084/forge-docs/](http://www.dlforgelab.com:8084/forge-docs/) | 免登录 | 架构指南、开发规范、插件手册、二次开发教程 |

### 🔗 仓库选型矩阵（按需选用）

| 仓库版本 | 适用人群与场景 | 仓库地址 |
|------|------|------|
| **Forge Admin**（本仓库） | **完整旗舰开源版**：微内核系统管理 + Flowable 流程 + AI 智能体 + 低代码应用中心 + AI 大屏 + 套打 + 多端 H5 | [Gitee 主仓](https://gitee.com/ForgeLab/forge-admin) · [GitHub 镜像](https://github.com/yaomindong1996/forge-admin) |
| **Forge Lite**（轻量姊妹版） | **极简若依风格版**：仅保留登录鉴权、组织用户角色菜单、字典、定时任务、消息与基础代码生成，零重型依赖、极速上手 | [Gitee - Forge Lite](https://gitee.com/ForgeLab/forge-lite) |

---

## 🔥 为什么选择 Forge Admin？

市面上已经有非常多优秀的传统 Java + Vue 中后台（如 RuoYi、芋道等），**Forge Admin 不是又一个重复造轮子的 CRUD 模板**，而是专门面向 **AI 时代（AI Agent 生成 + Vibe Coding 协同）** 重构的下一代企业应用底座：

| 对比维度 | 传统开源中后台框架 | 🚀 Forge Admin（本项目） |
| :--- | :--- | :--- |
| **AI 业务生成深度** | 仅支持基于数据库已有表做 Velocity/Freemarker 静态代码生成 | 内置 **AI 智能体引擎**：支持从 **自然语言 → 领域模型 → 低代码表单/列表 → Flowable 审批流 → 数据大屏** 全链路生成，且支持一键导出纯净源码包二次开发 |
| **AI 编程友好度**<br>*(Cursor / Claude Code)* | 缺乏 AI 上下文约束，AI 写业务极易破坏数据权限、乱写 Wrapper 查询、搞乱 Flyway 版本 | **国内罕见的 Agent-Ready 架构**：仓库内置 **13 套企业级 `.agents/skills`** + 渐进式 `AGENTS.md` + 踩坑记忆库 + `quality-gate` 复杂度/重复率门禁，让 AI 写出 100% 合规代码 |
| **工作流引擎体验** | 需开发人员手画复杂 BPMN 连线、手写 `${approvalResult == 'reject'}` 等 SPEL 表达式 | **Flowable 8.0 + AI BPMN 生成助手 + 业务向导配置**：一句话生成 BPMN 流程，驳回/退回/会签/按岗选人全向导化配置 |
| **数据可视化大屏** | 无内置大屏，或仅集成简单静态 ECharts 看板，需额外部署第三方报表系统 | 内置 **Forge Report AI 大屏平台**：对话生成大屏布局，内置 30+ 图表/3D/地图/装饰组件，支持真实 HTTP/数据池接入与一键发布 |
| **架构解耦与扩展** | 模块高度耦合，删减功能需到处注释代码 | **微内核 + 插件化架构**：`forge-starter-*`（技术底座）与 `forge-plugin-*`（业务插件）严格隔离，支持 `pnpm forge:plugin` 按需装配，支持 `npx forge-create` 一键初始化新工程 |
| **多数据库工程化** | 仅维护一份 MySQL 脚本，切换 PG / SQL Server 需手工改写大量 SQL | 原生维护 **MySQL 8 / PostgreSQL / SQL Server** 三套平行 Flyway 增量迁移与自动化校验 |

---

## 🛠️ Agent-Ready：专为 AI 编程打造的护栏体系

很多团队在使用 **Cursor、Claude Code、Chatbox、Windsurf** 等 AI 工具开发企业级 Java 后台时，经常遇到「AI 写查询漏掉数据权限」「Service 互相注入循环依赖」「前端单文件写到 3000 行无法维护」等痛点。

Forge Admin 将架构师经验直接沉淀为仓库级的 **AI 工程护栏（Agentic Engineering Guardrails）**，克隆仓库即可直接赋能你的 AI 编程助手：

- **📐 渐进式上下文导航**：根目录内置 `AGENTS.md`、`ARCHITECTURE.md`、`docs/DOMAIN.md` 与 `code-copilot/memory/pitfalls/`（踩坑记忆库），AI 会话启动即自动对齐多租户（`tenant_id`）、XML 数据权限（`DataScopeInterceptor`）与分层红线。
- **🧩 13+ 开箱即用的项目级 Skills（位于 `.agents/skills/`）**：

| Skill 名称 | 赋能 AI 助手的领域能力 |
| :--- | :--- |
| `forge-business-module-playbook` | 端到端业务模块总控编排（自动决策 Code-First 或 Low-Code 路径） |
| `forge-codegen-crud` | 标准分层 CRUD 代码生成（Controller / Service / Mapper XML / DTO / Vue3 页面） |
| `forge-lowcode-app-create` | 低代码套件、业务对象建模、表单设计与应用发布全流程 |
| `forge-business-flow-development` | Flowable 8.0 审批流集成、节点权限绑定与流程状态流转 |
| `forge-tenant-datascope` | 多租户上下文隔离与 Mapper XML 数据权限（`@DataScope`）零遗漏接入 |
| `forge-resource-permissions` | 动态菜单、按钮级权限、API 路径与 `@SaCheckPermission` 角色授权闭环 |
| `forge-form-contract` | `AiCrudPage` / `AiForm` 与流程任务表单 Provider 契约对齐 |
| `forge-message-integration` | 站内信、消息模板与事件通知集成 |
| `forge-collaboration-notify` | 企业微信、钉钉、飞书第三方群机器人与工作通知推送 |
| `forge-print-integration` | 纸张级可视化套打设计器、单据打印与 Provider SPI 扩展 |
| `forge-post-org-binding` | 组织部门树、岗位体系与审批流「按岗选人」绑定 |
| `forge-flyway-migration` | MySQL / PG / MSSQL 三库平行 Flyway 脚本生成与幂等校验 |
| `forge-project-init` | 基于模板一键派生新工程、插件安装升级与卸载管理 |

- **🛡️ 自动化结构质量门禁（`pnpm quality:check`）**：内置基于圈复杂度（Lizard）与代码重复率（jscpd）的回归拦截器，叠加文档拓扑检查（`scripts/docs-check.py`），从根源阻断 AI 生成「千行巨型类」与「复制粘贴屎山」。

---

## 🤖 AI 智能体引擎（内置 7 大研发与业务 Agent）

除了开发期的 AI Skills，Forge Admin 在运行态内置了完整的 **AI 智能体管理引擎**，统一接入 **阿里百炼（通义千问）、DeepSeek、OpenAI、智谱 GLM、Moonshot（Kimi）、Ollama 本地模型**，并支持 **MCP（Model Context Protocol）工具扩展**。

![AI 智能体管理](images/ai-agent.png)

| 内置智能体 | 核心场景与产出 |
|--------|------|
| 🧠 **低代码业务系统生成 Agent** | 输入一段业务需求描述 → 自动划分业务域、推导实体字段、生成数据模型与低代码应用草稿 |
| 📋 **流程 BPMN 生成助手** | 自然语言描述审批规则 → 自动生成符合规范的 Flowable BPMN XML 流程图并直接渲染 |
| 📊 **大屏生成助手** | 自然语言描述分析目标 → 自动编排数据可视化大屏布局、图表配色与指标卡片 |
| 🗄️ **CRUD 配置生成器** | 自然语言或表结构 → 自动生成前端 `AiCrudPage` 与 `AiForm` JSON 协议配置 |
| 🔧 **代码生成字段顾问** | 智能扫描数据库表字段 → 自动推荐 Java 类型、前端表单控件、字典绑定与正则校验规则 |
| 🏗️ **代码生成 Schema 构建器** | 从业务对话中提取实体关系 → 自动生成标准化建表 Schema |
| 💬 **企业智能客服 / 问数助手** | 支持独立会话管理、Prompt 模板版本化与草稿/发布/下线全生命周期治理 |

---

## 📊 AI 数据可视化大屏（Forge Report）

**Forge Report** 是项目原生内置的 AI 数据可视化低代码平台。无需额外部署第三方大屏系统：先用一句话让 AI 生成大屏初稿，再通过基於 **Leafer + ECharts 6** 的高性能画布调整图层、绑定真实业务 API，一键发布为独立大屏链接。

| 特性 | 说明 |
|------|------|
| **🤖 对话式生成** | 接入大模型后，通过自然语言直接生成大屏结构、图表布局与配色方案 |
| **🧩 丰富组件库** | 涵盖柱状/折线/饼图/雷达/热力/漏斗/水球/中国地图、滚动排名表、数字翻牌器、13 种科技边框与装饰组件 |
| **📡 真实数据池** | 支持静态 JSON、动态 HTTP 接口轮询、共享数据池与数据集绑定，轻松对接后端业务接口 |
| **⚡ 交互与事件** | 支持点击、双击、鼠标移入移出、生命周期事件及自定义 JS 脚本联动 |

| 登录页 | 项目工作台 |
|:---:|:---:|
| ![登录页](images/report/登录页.png) | ![项目列表](images/report/项目列表.png) |

| 可视化画布编辑器 | 多 AI 供应商配置 |
|:---:|:---:|
| ![画布编辑器](images/report/画布.png) | ![AI 供应商配置](images/report/AI供应商配置.png) |

---

## 🧠 低代码应用中心与 AI 代码生成

Forge Admin 打通了 **「0 代码极速上线」** 与 **「下载纯净源码深度二开」** 两条路径：
1. **普通业务场景**：在「低代码应用中心」通过 **AI 智能创建 / 模板 / Excel 导入 / 空白创建** 4 种方式建应用，拖拽设计表单与列表，配置业务流程画布后一键发布。
2. **复杂定制场景**：通过统一静态协议编译器，一键导出与在线配置 100% 对应的 **Vue 3 页面 + 标准 MyBatis-Plus Controller/Service/Mapper XML 源码包**，无缝移交研发团队继续迭代。

| 低代码应用中心 | 低代码应用开发工作台 |
|:---:|:---:|
| ![低代码应用中心](images/低代码应用中心.png) | ![低代码应用开发](images/低代码应用开发.png) |

| 低代码页面设计 | 可视化数据模型设计 |
|:---:|:---:|
| ![低代码页面管理](images/低代码页面管理.png) | ![数据模型设计](images/数据模型设计.png) |

| 业务流程编排画布 | AI 表单生成与模板配置 |
|:---:|:---:|
| ![业务流程画布](images/业务流程画布.png) | ![AI 表单生成](images/AI代码生成/AI表单生成.png) |

---

## 🖼️ 企业级中后台与移动 H5 矩阵

### 1. 核心后台管理与流程中心

| 登录页 | 工作台首页 |
|:---:|:---:|
| ![登录页](images/登录页.png) | ![工作台首页](images/新首页.png) |
| **多租户安全登录**<br>支持租户识别、图形验证码与会话保护 | **角色化工作台**<br>待办审批、快捷导航、系统公告与运行概览 |

| 组织与用户管理 | 动态菜单与资源授权 |
|:---:|:---:|
| ![用户管理](images/user-management.png) | ![菜单管理](images/菜单管理.png) |
| **左树右表组织联动**<br>部门树、岗位绑定、角色分配与数据范围控制 | **精细化 RBAC 权限**<br>动态路由菜单、按钮级指令权限与 API 资源鉴权 |

| Flowable 流程模型 | 在线 BPMN 流程设计 | 我的待办与审批时间轴 |
|:---:|:---:|:---:|
| ![流程模型](images/流程模型.png) | ![流程设计](images/流程设计.png) | ![我的待办](images/我的待办.png) |
| **流程模型生命周期**<br>模型版本管理、一键部署与流程监控 | **业务友好型 BPMN 设计器**<br>支持按岗选人、会签、退回与表单字段权限 | **全流程闭环追踪**<br>待办 / 已办 / 我发起的 / 抄送与流转时间轴 |

### 2. 移动端 H5 协同（uni-app 3 + Vue 3）

一套代码同时支持 **H5 网页、微信小程序、支付宝小程序**。业务表单在手机端与 PC 端协议互通，出差在外也能随时在手机上完成审批通过/驳回、查阅站内信通知。

![H5宣传图](images/h5宣传图.png)

---

## 🏛️ 系统架构与模块拓扑

![Forge 系统架构](images/forge-architecture.svg)

后端采用 **`forge-framework`（微内核） + `forge-starter-parent`（技术底座） + `forge-plugin-parent`（业务插件）** 三层解耦架构：

```text
forge-project/
├── forge-server/                    # 后端 Maven Monorepo (Java 17 + Spring Boot 4.1)
│   ├── forge-admin-server/          # 管理端主服务入口（聚合插件，默认 :8580）
│   ├── forge-report-server/         # AI 大屏报表服务（默认 :8581）
│   ├── forge-app-server/            # 移动端 H5 / App 接口服务（默认 :8583）
│   ├── forge-flow/                  # 独立 Flowable 8 流程服务与客户端（默认 :8081）
│   ├── forge-business/              # 业务扩展模块
│   ├── forge-framework/             # 微内核框架核心
│   │   ├── forge-dependencies/      # 统一 BOM 版本管理
│   │   ├── forge-plugin-parent/     # 业务插件：system / generator / flow / ai / job / message / print / mcp 等
│   │   └── forge-starter-parent/    # 技术组件：auth(Sa-Token) / tenant / datascope / orm / cache / crypto / excel / file
│   └── db/                          # mysql / postgresql / sqlserver 全量初始化与 Flyway 迁移脚本
├── forge-admin-ui/                  # 管理端前端（Vue 3.5 + Naive UI + Vite 7 + UnoCSS）
├── forge-report-ui/                 # AI 数据大屏前端（Vue 3 + Leafer + ECharts 6）
├── forge-h5-ui/                     # 移动端前端（uni-app 3 + Vue 3）
├── forge-docs/                      # VitePress 产品与开发文档站
├── docker-forge-admin/              # Docker Compose 一键编排与容器化部署配置
├── plugins-samples/                 # 可插拔源码包开发示例（forge-plugin-hello）
└── .agents/skills/                  # 13+ 企业级 AI 编程 Agent Skills
```

---

## 🚀 快速开始

### 方式一：Docker Compose 一键启动（推荐，最快体验）

仓库内置了完整的容器化编排目录 `docker-forge-admin/`，默认包含 MySQL、Redis、Admin 后端、Flow 流程服务与前端 Nginx：

```bash
# 1. 克隆仓库
git clone https://gitee.com/ForgeLab/forge-admin.git
cd forge-admin/docker-forge-admin

# 2. 复制环境变量配置并按需调整
cp .env.example .env

# 3. 启动全部容器服务（如需 PostgreSQL 可使用 --profile postgres）
docker compose up -d
```

---

### 方式二：使用 CLI 脚手架初始化你的新项目

如果你想基于 Forge Admin 快速派生一个干净的定制项目（自动替换包名、项目名与配置）：

```bash
npx --yes \
  --package git+https://gitee.com/ForgeLab/forge-create-cli \
  forge-create 你的项目目录/项目名称 \
  --template-git https://gitee.com/ForgeLab/forge-admin \
  --template-ref main
```

---

### 方式三：本地源码开发启动

#### 1. 环境准备

| 依赖环境 | 推荐版本 |
|------|----------|
| **JDK** | 17+ |
| **Node.js** | 20.19+（含 pnpm 8+） |
| **数据库** | MySQL 8.0+（或 PostgreSQL / SQL Server） |
| **缓存** | Redis 6.0+ |

#### 2. 初始化数据库

执行一键初始化脚本（自动导入 `forge-server/db/mysql/全量初始化SQL.sql`，后续增量迁移由 `forge-admin-server` 启动时通过 Flyway 自动执行）：

```bash
# 初始化基础库表与系统数据（追加 --with-demo 可同时导入演示数据）
bash forge-server/scripts/db/init-db.sh \
  --host 127.0.0.1 \
  --port 3306 \
  --database forge_admin \
  --user root \
  --password your_password \
  --with-demo
```

#### 3. 准备本地配置文件

```bash
# 复制各服务本地开发配置（请修改其中的 MySQL / Redis 连接信息）
cp forge-server/forge-admin-server/src/main/resources/application-dev.example.yml \
   forge-server/forge-admin-server/src/main/resources/application-dev.yml

cp forge-server/forge-flow/forge-flow-server/src/main/resources/application-dev.example.yml \
   forge-server/forge-flow/forge-flow-server/src/main/resources/application-dev.yml
```

> 可选服务（AI 大屏 `forge-report-server`、移动接口 `forge-app-server`）同样将各自 `src/main/resources/application-dev.example.yml` 复制为 `application-dev.yml` 即可。

#### 4. 启动后端与前端

```bash
# 启动后端主服务（默认 http://localhost:8580）
cd forge-server && mvn clean install -DskipTests
cd forge-admin-server && mvn spring-boot:run

# 启动管理端前端（默认 http://localhost:3000）
cd forge-admin-ui && pnpm install && pnpm dev
```

<details>
<summary>📌 <b>展开查看：可选服务启动命令（流程 / 大屏 / H5）与生产构建</b></summary>

```bash
# 【可选】独立流程服务（默认 http://localhost:8081）
cd forge-server/forge-flow/forge-flow-server && mvn spring-boot:run

# 【可选】AI 大屏后端（:8581）与大屏前端（http://localhost:3021/forge-report）
cd forge-server/forge-report-server && mvn spring-boot:run
cd forge-report-ui && pnpm install && pnpm dev

# 【可选】移动端 H5 接口（:8583）与 H5 前端（http://localhost:3009）
cd forge-server/forge-app-server && mvn spring-boot:run
cd forge-h5-ui && pnpm install && pnpm dev:h5
```

生产环境构建与 Nginx 反向代理配置请参考：[生产环境 Nginx 配置指南](docs/guides/nginx-config.md)。
</details>

<details>
<summary>📌 <b>展开查看：Flyway 数据库增量迁移与社区脚本导出规范</b></summary>

- **增量迁移目录**：表结构、字段、索引、系统资源等变更统一新增到 `forge-server/db/mysql/migration/`（命名：`V<版本号>__<lower_snake_case>.sql`，版本号须大于 `1.0.0` 且单调递增；启用 PG 时同步维护 `db/postgresql/migration/`）。
- **不可变原则**：已进入 `forge_schema_history` 的历史脚本禁止修改内容，修正需新增下一版本脚本。
- **幂等与多租户规范**：SQL 必须具备防重保护（`CREATE TABLE IF NOT EXISTS`、`INSERT ... WHERE NOT EXISTS`）；显式声明列名；业务内置数据统一使用 `tenant_id = 1`，严禁使用 `0`。
- **社区数据库同步导出**：
  ```bash
  bash forge-server/scripts/db/export-community-db.sh --dry-run
  bash forge-server/scripts/db/export-community-db.sh
  ```
</details>

---

## 🔌 插件生态与扩展机制

Forge Admin 支持通过 `pnpm forge:plugin` 将完整源码包安装到宿主工程中一起编译部署，保持架构轻量可控：

- 📖 [插件开发指南](plugins-samples/README.md)：源码包结构、权限与功能授权、Flyway 迁移、前端视图与交付边界
- 🔧 [插件安装、升级与卸载](.agents/skills/forge-project-init/references/plugins.md)：客户工程操作及恢复说明
- 💡 [Hello 社区插件示例](plugins-samples/forge-plugin-hello/README.md)：最小可交付插件样例与验证入口

---

## 💻 技术栈全景

| 领域 | 核心技术选型 |
|------|------|
| **后端核心** | Java 17 · Spring Boot 4.1.1 · MyBatis-Plus 3.5 · Sa-Token 1.45 · Flowable 8.0 · Undertow |
| **后端基建** | Redisson 3.34 · Dynamic-Datasource · Hutool 5.8 · EasyExcel 4.0 · Mapstruct-Plus 1.4 · P6Spy · Flyway |
| **前端核心** | Vue 3.5 · Naive UI 2.42 · Vite 7 · Pinia 3 · Vue Router 4.5 · UnoCSS 66 |
| **可视化与编辑器** | ECharts 6 · Leafer Editor 2.1 · BPMN.js 17 · CodeMirror 6 · uni-app 3 (H5/小程序) |
| **工程质量与文档** | ESLint 9 · VitePress 2.0 · Lizard & jscpd (质量门禁) · 13+ Agent Skills |

---

## ❓ 常见问题 (FAQ)

<details>
<summary><b>Q1: 为什么首次启动报数据库或 Redis 连接错误？</b></summary>

请确认已将 `application-dev.example.yml` 复制为 `application-dev.yml`，并修改为本地真实的 MySQL、Redis 地址与密码。
</details>

<details>
<summary><b>Q2: 前端请求后端失败怎么排查？</b></summary>

先确认后端 `:8580`（及 `:8081` 流程服务）是否已启动，再检查 `forge-admin-ui/.env.development` 中的 `VITE_HTTP_PROXY_TARGET` 和 `VITE_FLOW_PROXY_TARGET` 代理指向。
</details>

<details>
<summary><b>Q3: 如何查看和同步前后端系统版本号？</b></summary>

从 `1.2.0` 起统一维护系统发行版本。开发者只需维护根 POM 的 `revision`，运行 `pnpm version:sync` / `pnpm version:check` 即可同步与检查前端版本。详见 [系统版本维护指南](forge-docs/guide/release-version.md)。
</details>

---

## 🤝 参与贡献

非常欢迎提交 Issue 和 Pull Request！动手前请先阅读 [贡献指南 (CONTRIBUTING.md)](CONTRIBUTING.md)。

- **提交反馈**：请使用仓库内置的 Issue 模板提交 Bug 反馈或功能建议。
- **新人上手**：欢迎认领带有 [`good first issue`](https://gitee.com/ForgeLab/forge-admin/issues?q=is%3Aopen+label%3A%22good+first+issue%22) 标签的任务，任务详情见 [docs/community/good-first-issues.md](docs/community/good-first-issues.md)。

---

## 📮 社区交流与联系作者

项目合作、架构交流、插件共建或功能建议，欢迎扫码添加作者微信或加入技术交流群（**点亮 ⭐ Star 后添加微信，可备注领取内部插件开发与 Agent 实战资料**）：

<p align="center">
  <img src="images/wechat.png" width="200" alt="作者微信1">
  <img src="images/wechat1.png" width="200" alt="作者微信2">
  <img src="images/微信群.png" width="200" alt="微信交流群">
</p>

---

## 💖 开源赞助支持

感谢每一位朋友对 Forge Admin 持续迭代、维护与开源分享的支持！如果项目帮到了你的工作或业务交付，欢迎随心支持维护者喝杯咖啡 ☕。所有支持不分金额，均会永久记录在下方致谢名单中。

- 支持后可联系作者提供：**昵称、自定义备注/寄语、个人或企业主页链接**。

<p align="center">
  <img src="images/微信收款码.png" width="200" alt="支持维护">
</p>

### 🏆 赞助致谢名单

| 序号 |        微信昵称        |  赞助金额   |    赞助时间    | 个人诉求 / 备注            |
|:--:|:------------------:|:-------:|:----------:|:---------------------|
| 1  |     Jacstybao      | ¥30.00  | 2025-05-12 | 希望升级 springBoot4     |
| 2  |         白哥         | ¥200.00 | 2025-05-12 | 开源赞助                 |
| 3  |         *超         | ¥30.00  | 2025-05-12 | 开源赞助                 |
| 4  |         薛礼         | ¥100.00 | 2025-05-18 | 开源赞助                 |
| 5  |       Wenju        | ¥100.00 | 2025-06-04 | 开源赞助                 |
| 6  |         *升         | ¥100.00 | 2025-06-09 | 希望添加本体建模，Neo4j做图数据存储 |
| 7  | 曹人鹏-同享数字化eHR人力资源系统 | ¥200.00 | 2025-06-14 | 开源赞助                 |
| 8  |        丛海波         | ¥200.00 | 2025-06-25 | 开源赞助                 |
| 9  |       Wenju        | ¥100.00 | 2025-07-03 | 开源赞助                 |
| 10 |       Wenju        | ¥100.00 | 2025-07-06 | 开源赞助                 |
| 11 |      零落成泥碾作尘       | ¥10.00  | 2025-07-13 | 开源赞助                 |
| 12 |        苏宣宁         | ¥100.00 | 2025-08-03 | 开源赞助                 |
| 13 |       Wenju        | ¥100.00 | 2025-08-05 | 开源赞助                 |
| 14 |      脚本小猫²º²⁶      | ¥300.00 | 2025-08-24 | 开源赞助                 |
| 15 |         *刚         | ¥100.00 | 2025-09-09 | 开源赞助                 |
| 16 |       Wenju        | ¥100.00 | 2025-09-16 | 开源赞助                 |

---

## 📄 开源协议说明

Forge Admin 采用 **Apache 2.0** 开源协议，允许个人及企业免费商业使用，但使用过程中必须完整保留原作者版权与 Copyright 相关信息：

1. 项目根目录须完整保留 `LICENSE` 协议文件；
2. 若对源码进行修改，必须在改动文件内标注修改说明；
3. 修改后的文件、衍生代码需携带原始代码协议、项目相关商标声明；
4. 二次开发并对外商用发布的产品，若集成多款开源组件，需新增 `NOTICE` 文件并附带完整 Apache LICENSE，不得篡改或覆盖原 Apache 2.0 协议条款。
