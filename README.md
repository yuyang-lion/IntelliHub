<div align="center">

<img src="./docs/assets/logo.svg" width="88" height="88" alt="IntelliHub 智枢 Logo" />

# IntelliHub · 智枢

**企业级 MCP、AI Skill 与 CLI 统一管理平台（Enterprise MCP, Skill & CLI Governance Platform）**

**简体中文** | [English](./README.en.md) | [Русский](./README.ru.md) | [日本語](./README.ja.md) | [한국어](./README.ko.md) | [Deutsch](./README.de.md)

[官方网站](https://yuyang-lion.github.io/IntelliHub/) · [动态交互架构图](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [产品使用手册](./docs/intellihub_user_manual.md) · [版本发布日志 (Releases)](https://github.com/yuyang-lion/IntelliHub/releases)

[![CI](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml/badge.svg)](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/yuyang-lion/IntelliHub?color=2563eb)](https://github.com/yuyang-lion/IntelliHub/releases)
[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](./LICENSE)
[![Vue 3](https://img.shields.io/badge/Frontend-Vue_3_+_Vite_6-42b883.svg)](./frontend-vue)
[![Spring Boot 3](https://img.shields.io/badge/Backend-Spring_Boot_3_+_Java_17-6db33f.svg)](./backend-java)
[![MySQL 8.0](https://img.shields.io/badge/Database-MySQL_8.0-4479a1.svg)](./backend-java/src/main/resources/sql/schema.sql)
[![Docker](https://img.shields.io/badge/Deploy-Docker_Compose-2496ed.svg)](./docker-compose.yml)

</div>

---

**智枢（IntelliHub）** 是一套面向企业生产环境的 **AI 能力统一治理与零信任网关平台**，将分散在组织内的 **MCP（Model Context Protocol）服务、vMCP 能力包（虚拟聚合 MCP）、AI Skill（`SKILL.md`）与企业级 CLI 工具** 纳入同一套「注册发现 → 审批上架 → 零信任网关调用 → 运行时内容防护 → 全链路追踪与审计」闭环。

平台基于 **Vue 3 + Spring Boot 3 + Java 17 + MyBatis-Plus + MySQL 8.0 + bpmn-js** 构建，采用 **单端口（`8080`）内嵌交付** 与 **全栈 6 国语言自动探测** 架构，开箱即用。

> 📌 各版本的详细新增能力与演进记录请查阅 **[GitHub Releases](https://github.com/yuyang-lion/IntelliHub/releases)**。

---

## 平台核心功能

### 1. 四域评测基准、统一员工工作台与 AI 能力中心
- **四域在线评测基准与真实执行 LIVE（`/console/c16` · v5.2 新增）**：覆盖 MCP / Skill / CLI / vMCP 专属评测模式，支持动态下拉强绑定平台已注册插件及四类资产页一键跳转；支持 **JSON / JSONL / CSV / YAML** 评测集上传解析（落盘前自动密钥/PII 脱敏）+ 4 域标准模板下载 + 评测集导出 + 历史 Trace 站内弹窗沉淀；支持用例级只读测试夹具（Fixture）上传；提供 **安全演练（DRY_RUN）** 与 **真实执行（LIVE）** 双模切换（MCP 真实 `tools/list`+`tools/call` 过 SSRF 防护、Skill 真实 `SKILL.md`+LLM 双路对比、CLI 复用 `CliSandboxExecutor` 与命令策略、vMCP 实测净省 Token 与 `Fail-Closed`，高危写操作自动降级零副作用拦截），输出双版本 Diff、矩阵对比、裁判证据引述（Evidence Quotes）并与 BPMN 审批详情窗门禁实时联动。
- **统一员工工作台（`/portal/workbench` · v5.1 新增）**：员工登录后默认进入个人工作台，保留完整 8 项顶栏导航（`工作台` | `MCP 广场` | `Skill 广场` | `CLI 广场` | `vMCP 能力包` | `AI 实验场` | `我的服务与凭证` | `流程中心`）。内置通栏居中问候与 `⌘K` 全局指令搜索框（实时联想资产与待办，支持携带 `?q=` / `?mcp=` / `?skill=` 直达 AI 实验场）；左侧常驻个人档案、PAT 一键管理与近 7 日调用量/成功率/趋势图及个人偏好抽屉；右侧集成 SoD-001 待办审批卡片（支持原地弹出完整审批详情窗，背景保留在工作台不跳走）、4 类已获权能力页签与同部门高频未开通资产推荐。
- **MCP 能力广场与标准网关**：统一纳管 Remote（Streamable HTTP / SSE）与 Local（STDIO）MCP 服务，原生兼容 JSON-RPC 2.0 协议，提供在线工具调测（Tool Inspector）、自助试用、正式授权申请及一键生成 AI IDE 接入配置。
- **vMCP 能力包（虚拟聚合 MCP）**：按岗位或角色将原生 MCP、存量 API 代理与 CLI 封装中的精选工具聚合成 **1 条统一网关入口**（`/mcp/bundle/{code}`），支持工具白名单裁剪、防冲突域前缀、员工视角预览（Preview as User）与热更新；提供 **标准直接暴露** 与 **动态工具发现（仅暴露 2 个元工具，省 65%+ Token、消除客户端超工具上限告警）** 双模式。
- **AI Skill 技能广场与客户端适配**：遵循 `SKILL.md` 目录树规范，支持渐进式披露文件预览、Prompt 注入与脚本 AST 安全扫描、真实安装/收藏统计；内置「接入客户端管理」集中维护 `Cursor`、`WorkBuddy`、`Claude Code`、`Antigravity`、`Dify` 及管理员自定义目标客户端的安装路径与命令模板。
- **企业级 CLI 管理平台**：统一治理企业自研、商业厂商与开源 CLI，支持真实二进制制品包上传与 SHA-256 签名校验、多版本切换/回滚/漏洞强制升级召回及面向本地老版本的 PAT 更新服务；落地 **本地受控启动器 `ih`（零落盘内存态凭据注入 + 高危命令异步 HITL 轮询放行）** 与 **云端隔离沙箱 `CliSandboxExecutor`（`SUBPROCESS` / `DOCKER`，零 `sh -c`、超时强杀、输出脱敏）** 双模运行，支持 4 级子命令护栏及一键转换配套 Skill / MCP。

### 2. 存量系统零代码封装与生态互通
- **存量 API 零代码封装引擎**：支持 OpenAPI 导入、手工录入与网关同步，AES-256-GCM 托管多形态上游认证凭据，零代码生成受控 `API_WRAPPER` MCP 并由网关执行透明 HTTP 代理。
- **Nacos 服务 / OpenAPI 双向同步**：支持配置多套 Nacos 集群与命名空间，正向自动拉取 Spring Cloud / Dubbo 微服务实例与 OpenAPI 文档一键封装为受控 MCP（强制走审批流）；反向可将已审批上架且健康的 MCP / Skill 元数据以标准 `nacos-ai-registry/v1` 格式同步注册至 Nacos AI Registry。
- **官方标准 MCP Registry API**：对外暴露兼容 `mcp-registry/v0.1` 的只读发现接口（`GET /v1/servers` 与 `/v1/servers/{namespace}/{name}`），严格脱敏输出 `healthSummary`，支持可选 Bearer 鉴权、30s 快照缓存并自动隐藏已熔断服务。
- **统一多版本工作台**：MCP、Skill 与 CLI 共享「运行中 / 在研 / 历史归档」多版本演进体系，支持审批后原子切流与一键回滚。

### 3. 零信任安全与 OWASP 运行时防护
- **分层凭证与上架硬锁**：提供企业应用 API Key（`app_live_*`）与个人访问令牌 PAT（`ih_pat_*`），支持 24 小时双活平滑轮换；全栈强锁仅通过审批上架（`PUBLISHED && LISTED`）的资产允许暴露与调用。
- **防 Rug-Pull 契约防篡改熔断**：资产审批上架自动锁定规范化 Tools SHA-256 基线指纹，实时检测多语种 Prompt 注入与契约静默篡改；发现异常立即熔断单 MCP 网关（`403 CONTRACT_DRIFT_BLOCKED`），并对关联 vMCP 能力包执行 **局部隔离**（仅屏蔽异常源工具，其余健康工具不中断），支持逐行 Diff 核查与安全复审。
- **响应 PII 与密钥红线实时脱敏**：全网关响应链路默认开启敏感数据自动掩码（手机号、身份证、银行卡、邮箱与自定义防 ReDoS 正则），内置强制锁定不可关闭的 **密钥红线规则**（`sk-*`、`AKIA*`、`ih_pat_*`、私钥等），配套零副作用安全演练台。
- **出网 SSRF 防火墙与网络治理**：`OutboundUrlGuard` 内置 4 项不可绕过 SSRF 底线（阻断回环、云元数据、高危端口与 3xx 重定向），同步守护 API 代理、Nacos 集群、CLI 制品源、OIDC 发现与 SIEM 外推端点；配套平台域名 HTTPS 证书托管与跨网段网络开通审批流。

### 4. 企业级 IAM、单点登录与 BPMN 2.0 审批编排
- **组织架构与动态 RBAC / SoD**：支持多级组织架构、账号生命周期（激活/离职实时踢出 JWT）与数据库驱动的动态权限菜单（`iam_permission_menu`），全栈打通角色数据范围（`dataScope`）隔离；内置双栏组织树形批量选人器与动态职责分离（SoD）规则校验。
- **企业单点登录（OIDC PKCE）与会话安全**：完整实现 OIDC Authorization Code + PKCE (S256) + JWKS RS256 验签、属性映射与首次登录自动开户；支持强制 SSO + 超管应急通道、PBKDF2-SHA256 密码存储、DB 级多副本失败锁定（HTTP 423）、动态会话时长、在线会话强踢及跨标签页 401 同步回收。
- **可视化 BPMN 2.0 审批与流程中心**：内置 `bpmn-js` 流程设计器与「分类红线 > 机构特例 > 平台全局」两层路由引擎，统一承载 MCP / Skill / CLI / vMCP 发布、版本升级、授权订阅、高危 HITL 与网络开通审批；流程中心支持转办、加签、抄送、委派、4 步网关连通性探测与站内通知。
- **渠道连接器与多语种移动审批 H5**：内置极简「渠道连接器」管理中心，按需安装并配置飞书 / Lark、Slack、钉钉、企业微信、Microsoft Teams、Google Chat、Webhook 及自定义企业渠道（支持多实例新建、企业应用 `App ID / App Secret` 与 Webhook 双模式 AES-256 加密托管及真实连通性校验）；BPMN 节点按需挂载已启用连接器，自动推送原生审批卡片并附带 6 语种移动审批 H5（`/m/approve/:orderNo`，内置 `SOD-001` 防自审与 `CLI_HITL` 60s 倒计时）。

### 5. 全链路可观测、资产健康度与 SIEM 审计
- **6-Tab 只读防篡改审计中心**：覆盖 MCP 调用日志、CLI 执行与更新审计、管理操作（Before/After JSON Diff）、登录安全与拦截、SIEM 实时外推及全链路 Trace，敏感字段落库前自动脱敏，支持 CSV/JSON 导出。
- **全链路分布式 Trace 瀑布流与风险画像**：自动采集跨 vMCP、MCP 网关、契约校验、SSRF 防护、上游 API/CLI 沙箱与 PII 脱敏的毫秒级 Span，支持从审计日志一键穿透甘特瀑布流抽屉（含网关治理开销占比、耗时瓶颈高亮与直达关联资产），并提供慢调用 P95/P99 Top 排行及部门风险画像。
- **透明三维资产健康度与安全策略拓扑**：对 MCP / Skill / CLI 按安全合规、运行稳定、维护活跃三维 0→100 透明评分（逐条展示 `checks` 与 100% 真实 DB 7 日调用趋势，护栏拦截不误扣稳定分），MCP 详情页同步提供 4 段式安全策略与流量链路可视化拓扑。
- **SIEM 实时日志外推**：支持 `WEBHOOK_JSON`、`SPLUNK_HEC`、`OTLP_HTTP`、`SYSLOG_HTTP` 4 种协议，鉴权 Token AES-256 加密存储，内置有界异步队列、指数退避重试与连通性诊断。

### 6. 双引擎 AI 实验场、多副本 HA 与 K8s 生产交付
- **AI 双引擎实验场**：同步挂载多个 Skill 与 Remote MCP（含 API / CLI 封装服务），对接多供应商大模型（API Key AES-256 密文存储），高危工具触发人工二次确认（HITL）。
- **分布式多副本高可用（HA）与 K8s 生产交付**：内置零依赖纯 JDK RESP2 Redis 客户端与可插拔 `DistributedStateProvider`（`APP_STATE_MODE=AUTO`：不配 `APP_REDIS_URL` 时 100% 保持单机零配置内存态，配置后无缝切入多副本协同），覆盖全集群 Lua 滑动窗口 QPS 限流、Pub/Sub（`ih:cache:invalidate`）缓存与安全策略毫秒级广播、`CLI_HITL` / OIDC 原子防重放锁、K8s 存活/就绪探针（`/api/v1/health/live` & `/ready`）与优雅停机排空 SIEM 队列；管控台内置「集群高可用与运行态」拓扑看板与自检工具，配套标准 Kubernetes Helm Chart（`deploy/helm/intellihub/`）与 2 副本双活 `docker-compose.ha.yml`。
- **全栈 6 国语言 & 企业级交互**：支持简体中文、English、Русский、日本語、한국어、Deutsch 自动探测与前后端同步本地化；全站表格统一分页、列锁定与列宽拖拽记忆；内置自动化单元测试（112 项）、端到端回归（28 套件）、Helm Lint 与多语言门禁。

---

## 为什么选择智枢？（与常见方案定位对比）

智枢（IntelliHub）并非替代 Agent 应用编排平台，而是补齐企业规模化落地 AI 时最关键的 **「能力供给侧与零信任治理底座」**：

| 核心能力维度 | **IntelliHub 智枢** | 轻量 MCP 网关 / Proxy | MCP 目录 / Registry | 通用 Agent 编排平台 |
| :--- | :---: | :---: | :---: | :---: |
| **四类 AI 资产统一治理**（MCP + vMCP + Skill + CLI） | **原生全覆盖** | 仅 MCP 转发 | 仅元数据目录 | 侧重应用/工作流编排 |
| **vMCP 能力包 & 动态工具发现（省 65%+ Token）** | **内置** | 部分支持 | 不支持 | 需逐应用手工勾选 |
| **存量 API 零代码封装 & Nacos 双向同步** | **内置** | 有限支持 | 不支持 | 需手工配插件/HTTP 节点 |
| **企业级 CLI 受控启动（零落盘 `ih`）与云端隔离沙箱** | **内置** | 不支持 | 不支持 | 不支持 |
| **OWASP 运行时护栏**（防 Rug-Pull 熔断 / PII & 密钥红线 / SSRF） | **内置** | 基础鉴权/限流 | 不支持 | 有限内容过滤 |
| **可视化 BPMN 2.0 多级审批、SoD 防自审 & 高危 HITL** | **内置** | 不支持 | 不支持 | 基础工作流确认 |
| **全链路 Trace 瀑布流、三维健康度评分 & SIEM 实时外推** | **内置** | 基础访问日志 | 不支持 | 对话级追踪为主 |
| **官方标准 MCP Registry API（`/v1/servers`）** | **内置** | 少数支持 | 核心能力 | 不支持 |
| **企业 IAM、OIDC PKCE SSO、多租户 `dataScope` 与 6 语种** | **内置** | 有限支持 | 有限支持 | 视版本而定 |
| **交付形态** | **单端口 8080 / K8s 多副本 HA** | 网关进程 | 目录服务 | 多组件部署 |

---

## 系统架构图

> 💡 **在线动态交互架构图**：支持点击真实源码节点查看路由与表结构、关键词筛选及核心业务链路动画演示 → **[打开动态架构图](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html)**

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/architecture.svg" alt="IntelliHub 智枢 全栈系统架构图" width="100%" />
  </a>
</p>

---

## 文档与资源

| 资源 | 说明 | 入口 |
| :--- | :--- | :--- |
| **官方网站（6 国语言）** | GitHub Pages 托管产品官网 | <https://yuyang-lion.github.io/IntelliHub/> |
| **动态交互架构图** | 源码节点探查 + 核心链路动画演示 | [在线体验](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [矢量图](./docs/assets/architecture.svg) |
| **产品使用手册** | 门户/管控全功能操作、IDE/CLI 接入与运维排障 | [docs/intellihub_user_manual.md](./docs/intellihub_user_manual.md) |
| **版本发布日志** | 各版本详细新增特性与升级记录 | [GitHub Releases](https://github.com/yuyang-lion/IntelliHub/releases) |

---

## 快速启动

### Docker Compose（单机 / 2 副本双活 HA）与 K8s Helm 部署
```bash
git clone https://github.com/yuyang-lion/IntelliHub.git
cd IntelliHub
cp .env.example .env   # 请修改数据库密码、随机安全密钥与 APP_INIT_PASSWORD（生产建议设 APP_INIT_MUST_CHANGE_PASSWORD=true）

# 单机模式（仅依赖 MySQL 8.0，单端口 8080）
docker compose up -d --build

# 2 副本双活 HA 演练（app-1 + app-2 + Nginx + Redis 7 + MySQL 8.0）
docker compose -f docker-compose.ha.yml up -d --build

# Kubernetes 生产部署（Deployment / HPA / PDB / Ingress / Liveness & Readiness 探针）
helm upgrade --install intellihub ./deploy/helm/intellihub --namespace intellihub --create-namespace
```

### 本地单端口一键构建启动
```bash
cp .env.example .env
./scripts/build-and-start.sh
# 访问 http://127.0.0.1:8080
```

## MCP Streamable HTTP 网关调用示例
```bash
curl -X POST http://127.0.0.1:8080/mcp/v1/M0060100021 \
  -H "Authorization: Bearer ih_pat_your_personal_access_token" \
  -H "Content-Type: application/json" \
  -d '{"jsonrpc":"2.0","id":1,"method":"tools/list"}'
```

---

## 常见问题（FAQ）

<details>
<summary><strong>Q1. 智枢（IntelliHub）与 Dify / Coze / FastGPT 等 Agent 编排平台是什么关系？</strong></summary>

两者是**上下游互补**关系：Agent 编排平台负责构建对话应用与 Prompt 工作流，而智枢位于其下层，专门解决企业规模化接入时的 **能力供给与零信任治理**——将分散的 MCP、vMCP、AI Skill 与企业 CLI 统一纳入 BPMN 2.0 审批、防 Rug-Pull 契约保护、响应 PII/密钥脱敏、全链路 Trace 与 SIEM 审计。Agent 平台或 IDE 只需接入智枢暴露的标准网关入口即可安全调用全部授权能力。
</details>

<details>
<summary><strong>Q2. Agent 同时调用多个 MCP 时，vMCP 能力包的「动态工具发现」如何运作、为何能省 65%+ Token？</strong></summary>

当多个 MCP 被聚合进同一个 vMCP 能力包（`/mcp/bundle/{code}`）时，开启「动态工具发现」后，智枢只向客户端暴露 <code>discover_tools</code> 与 <code>invoke_tool</code> 两个轻量元工具，不再把几十上百个底层 Tool Schema 一次性塞进每轮对话上下文。Agent 按需检索最匹配的受控工具并通过 <code>invoke_tool</code> 代理执行，既可将上下文 Token 消耗降低 65%+，又彻底消除 Cursor / WorkBuddy 等客户端的「超过 80 工具上限」告警。
</details>

<details>
<summary><strong>Q3. 纳管企业自研或开源 CLI 时，如何确保开发者本机不落盘敏感密钥？</strong></summary>

通过智枢受控启动器 <code>ih</code> 与云端沙箱双模架构：敏感凭据（如 KubeConfig、数据库 Token、云厂商 AK/SK）全程以 AES-256-GCM 密文托管在服务端；执行普通命令时仅在内存中瞬时注入环境变量、进程结束即销毁；命中 4 级护栏中的高危子命令（<code>HIGH_RISK</code>）时自动挂起并触发 HITL 人工确认，审批通过后仅下发 60 秒一次性凭据，禁止二次重放（返回 `409`）。
</details>

<details>
<summary><strong>Q4. 存量 REST API、Spring Cloud 或 Dubbo 微服务如何低成本接入？</strong></summary>

无需改动原有业务代码：可通过「存量 API 零代码封装」导入 OpenAPI 规范自动生成受控 <code>API_WRAPPER</code> MCP；若企业已部署 Nacos，可在「Nacos 双向同步」中配置集群与命名空间，自动拉取存量微服务与 OpenAPI 文档一键生成受控 MCP（强制走审批流），并支持将已上架的健康 MCP / Skill 反向注册回 Nacos AI Registry。
</details>

<details>
<summary><strong>Q5. 没有公网或 Redis，能在纯内网单机快速部署吗？</strong></summary>

可以。平台采用 **单端口（`8080`）内嵌交付** 架构，仅依赖 MySQL 8.0，通过 Docker Compose 或 `./scripts/build-and-start.sh` 即可在几分钟内启动全部门户、管控台、BPMN 引擎与零信任网关能力，无需外网连接或额外中间件。
</details>

<details>
<summary><strong>Q6. 是否兼容官方 MCP Registry 协议、主流 AI IDE 及企业现有 SIEM？</strong></summary>

全部原生兼容：对外提供符合 <code>mcp-registry/v0.1</code> 规范的只读发现接口 <code>GET /v1/servers</code>；内置面向 `Cursor`、`WorkBuddy`、`Claude Code`、`Antigravity`、`Dify` 及自定义客户端的一键配置生成；支持通过 `WEBHOOK_JSON`、`SPLUNK_HEC`、`OTLP_HTTP`、`SYSLOG_HTTP` 将审计与拦截事件实时外推至企业 SIEM 平台。
</details>

---

## 联系与交流

如需企业部署咨询、架构交流或商务合作，欢迎通过以下方式联系：

- **邮箱**：[bjauto@gmail.com](mailto:bjauto@gmail.com)
- **问题与建议**：[GitHub Issues](https://github.com/yuyang-lion/IntelliHub/issues)

---

## 开源协议（License）

本项目采用 **[GNU Affero General Public License v3.0（AGPLv3）](./LICENSE)** 开源协议发布。
