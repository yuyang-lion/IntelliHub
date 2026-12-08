# 智枢 IntelliHub —— 企业级 MCP 与技能管理平台

> **英文名**：IntelliHub ｜ **中文名**：智枢 ｜ **定位**：企业级 MCP 与技能管理平台  
> **官方网站（GitHub Pages · 6 国语言）**：<https://yuyang-lion.github.io/IntelliHub/>  
> **GitHub 仓库**：<https://github.com/yuyang-lion/IntelliHub>  
> **开源协议**：[GNU Affero General Public License v3.0 (AGPLv3)](./LICENSE)  
> **国际化支持**：`简体中文` · `English` · `Русский` · `日本語` · `한국어` · `Deutsch`（应用前端与官方网站均内置实时语言切换）

**智枢（IntelliHub）**是面向企业的 **MCP（Model Context Protocol）+ AI Skill** 统一注册、零信任网关鉴权、BPMN 2.0 审批编排与双引擎调试平台（Vue 3 + Spring Boot 3 + MyBatis-Plus + MySQL 8.0 + bpmn-js），采用单端口（`8080`）生产架构，开箱即用。

---

## 全栈系统架构图

> 💡 **交互式动态架构图**：支持点击全部 22 个架构节点查看源码/路由/表结构，并支持 **4 条核心业务链路（MCP 网关鉴权 / Skill 分发 / BPMN 审批 / AI 实验场 HITL）** 的动态数据流动画与单步演示：
> 👉 **[打开全栈动态交互架构图 (`docs/architecture/intellihub_architecture.html`)](./docs/architecture/intellihub_architecture.html)**

```mermaid
flowchart TB
    subgraph Clients["01 · 接入端与外部生态 (Clients & External)"]
        BROWSER["🌐 企业 Web 浏览器<br/>门户 / 管控台 / 流程中心"]
        IDE["💻 AI IDE & Agent<br/>Cursor / Claude Code / Antigravity"]
        SSO["🔐 企业 4A / SSO<br/>OIDC / 短信 OTP / 账密"]
        UPSTREAM["☁️ 上游 MCP / LLM / Webhook<br/>业务 API · 多模型供应商 · 通知"]
    end

    subgraph Frontend["02 · 前端呈现层 (Vue 3 + Vite 6 + Vue Router 4 + bpmn-js)"]
        PORTAL["🏪 门户广场 (P01–P05)<br/>MCP 广场 · Inspector · 双活密钥"]
        SKILLS["🧩 Skill 广场 (S01–S02)<br/>SKILL.md 目录树 · 4 种安装"]
        PG["🤖 AI 实验场 (P04)<br/>MCP + Skill 双引擎 · HITL"]
        PC["📋 流程中心 (P06)<br/>待办 · 已办 · 抄送 · 委派"]
        CONSOLE["⚙️ 管控运营中心 (I01–I04, C01–C09)<br/>IAM · SoD · API 封装 · BPMN 设计器 · 模型配置"]
    end

    subgraph Gateway["03 · 统一接入与零信任安全层 (Spring Boot 3 :8080)"]
        SPA["🧭 SpaForwardController<br/>History 路由回退 · no-store 禁缓存"]
        AUTH["🔒 AuthSessionFilter<br/>严格 JWT Bearer 鉴权 · 冻结/销户拦截"]
        MCPGW["⚡ MCP Streamable HTTP 网关<br/>/mcp/v1/{code} · OBO · 双活密钥 · DLP"]
    end

    subgraph Services["04 · 业务控制器与核心引擎层 (Java 17 + MyBatis-Plus)"]
        CTRL["📦 8 大 REST Controllers<br/>Portal / Skills / Process / Console / IAM / Model / Notify / Workflow"]
        BPMN["🔄 BpmnWorkflowEngine<br/>BPMN 2.0 解析 · SoD · 条件分支 · ServiceTask 自动上架"]
        SEC["🗝 CryptoService & NotificationService<br/>AES-256 加密 · HS256 JWT · 站内信 & Webhook"]
    end

    subgraph Storage["05 · 持久化存储与运行时 (MySQL 8.0 · 26 张表)"]
        DB_IAM[("🗄 IAM 身份域 (9 表)")]
        DB_MCP[("🗄 MCP 治理域 (7 表)")]
        DB_SKILL[("🗄 Skill & 模型域 (4 表)")]
        DB_WF[("🗄 流程 & 通知域 (6 表)")]
    end

    BROWSER --> SPA
    BROWSER --> AUTH
    IDE --> MCPGW
    SSO --> AUTH

    SPA --> PORTAL
    PORTAL & SKILLS & PG & PC & CONSOLE --> AUTH

    AUTH --> CTRL
    MCPGW --> SEC
    MCPGW --> DB_MCP
    MCPGW --> UPSTREAM

    CTRL --> BPMN
    CTRL --> SEC
    CTRL --> DB_IAM & DB_MCP & DB_SKILL
    BPMN --> DB_WF
    BPMN --> SEC
    SEC --> UPSTREAM
```

---

## 核心文档与交互资产（v4.0 最新版）

| 文档 / 资产 | 说明 | 路径 |
| :--- | :--- | :--- |
| **动态交互架构图** | 5 层架构 + 22 节点源码/表结构探查 + 4 条核心链路单步动画演示 | [docs/architecture/intellihub_architecture.html](./docs/architecture/intellihub_architecture.html) |
| **产品需求文档 (PRD v4.0)** | 完整覆盖智枢门户侧（P01–P06, S01–S02）与管控侧（I01–I04, C01–C09） | [docs/intellihub_prd_v4.0.md](./docs/intellihub_prd_v4.0.md) |
| **技术规格说明书 (Spec v4.0)** | 单端口架构、JWT 零信任安全、26 表 ER 模型、API 契约与部署规格 | [docs/intellihub_spec_v4.0.md](./docs/intellihub_spec_v4.0.md) |
| **高保真交互原型 (v4.0)** | 可点击浏览的智枢全站 18 页面高保真 HTML 原型画板 | [docs/prototype/intellihub_prototype.html](./docs/prototype/intellihub_prototype.html) |
| **产品使用手册 (v4.0)** | 面向普通员工、提供者、审核员与管理员的端到端操作与运维指南 | [docs/intellihub_user_manual.md](./docs/intellihub_user_manual.md) |

---

## 快速启动

### 方式一：本地单端口一键构建启动（推荐开发体验）
```bash
# 1. 复制环境变量配置（配置本地 MySQL 密码等）
cp .env.example .env

# 2. 一键构建 Vue 3 前端、打包 Spring Boot Fat JAR 并启动 8080 端口
./scripts/build-and-start.sh

# 访问 http://127.0.0.1:8080
```

### 方式二：Docker Compose 一键部署（推荐生产/演示环境）
```bash
docker compose up -d --build
# 访问 http://127.0.0.1:8080
```

---

## 已完整实现的 18 个核心功能模块

### 门户侧（Portal）
- **`A01` 统一身份登录页**：支持企业 4A / SSO、短信验证码、账号密码登录（支持 `APP_DEMO_MODE` 控制演示账号快捷入口）。
- **`P01` MCP 广场首页**：全局实时检索、分类导航（我的服务 / 精选服务 / 全部服务 / 业务分类）、Remote/Local & Streamable HTTP/SSE 筛选。
- **`P02–P03` MCP 服务详情、订购与 Tool Inspector**：参数 Schema 抽屉、自助试用、正式授权工单（含工具白名单多选）、在线调用调试与高危 HITL 二次确认。
- **`S01–S02` Skill 技能广场与详情**：遵循 `SKILL.md` 渐进式披露标准，提供多文件目录树在线预览、安全扫描报告、关联 MCP 跳转及 **CLI / IDE JSON / Git / 离线 Zip** 四种安装方式。
- **`P04` AI 双引擎实验场**：多模型切换（联动 C09 配置）、同时挂载最多 3 个 Skill + 5 个 Remote MCP、工具入参/出参折叠卡片、内联图表渲染与高危 HITL 放行/拦截。
- **`P05` 我的服务与凭证中心**：试用/正式授权管理、**24 小时双活密钥轮换（Rotate）**、紧急吊销（Revoke）与已安装 Skill 管理。
- **`P06` 统一流程中心**：汇聚待办（顶部导航红点角标）、已办、我发起的、抄送给我与审批委派，支持富文本审批意见与 `bpmn-js` 实时高亮流程图。

### 管控运营侧（Console · RBAC 动态菜单）
- **`I01–I04` IAM 身份与认证治理**：组织与服务机构、用户与冻结销户、角色权限矩阵与 SoD 职责分离规则、4A/OIDC 认证源与网关鉴权配置。
- **`C01` 机构与应用管理**：多租户服务机构与应用登记、密钥管理员绑定与 QPS 上限管理。
- **`C02` MCP 全生命周期管理**：草稿 → 提交审批 → 发布 → 上架/下架/精选，支持自动探测后端 Tools。
- **`C03` 存量 API 零代码封装向导**：多选存量企业 API 一键封装为托管 MCP 服务并同步至广场。
- **`C04` 审批与连通性验证工作台**：统一待办队列、4 步一键网关连通性探测（TLS + initialize + ping + tools/list）、SoD 校验与审批生效。
- **`C05` 域名证书与网络策略管理**：TLS 证书到期预警与网络白名单策略管理。
- **`C06` 监控大盘与全链路审计中心**：按 TraceID / MessageID 精确溯源、链路详情抽屉与一键导出 CSV。
- **`C07` BPMN 2.0 可视化流程设计器**：基于 `bpmn-js` 拖拽编排审批节点、条件网关与自动上架 ServiceTask。
- **`C08` Skill 资产与安全扫描治理**：Skill 提交、Prompt 注入与脚本 AST 安全扫描、版本发布与精选管理。
- **`C09` 大模型供应商与模型配置**：多供应商接入、AES-256 加密存储 API Key、连通性测试与默认模型切换。

---

## 真实 MCP Streamable HTTP 网关端点示例
```bash
# 支持标准 JSON-RPC 2.0 (initialize / ping / tools/list 含 Context Narrowing 动态裁剪)
curl -X POST http://127.0.0.1:8080/mcp/v1/M0060100021 \
  -H "Authorization: Bearer mcp_live_7e3a91c4b2f08d61a9e2c118" \
  -H "Content-Type: application/json" \
  -d '{"jsonrpc":"2.0","id":1,"method":"tools/list"}'
```

---

## 开源协议（License）

本项目采用 **[GNU Affero General Public License v3.0（AGPLv3）](./LICENSE)** 开源协议发布。详情请参阅根目录 [LICENSE](./LICENSE) 文件。
