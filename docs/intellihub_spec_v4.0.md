# 智枢 IntelliHub 系统架构与技术规格说明书（Spec v4.0）

> **项目名称**：智枢（IntelliHub）—— 企业级 MCP 与技能管理平台  
> **规格版本**：v4.0（2026-12-08）  
> **GitHub 仓库**：<https://github.com/yuyang-lion/IntelliHub>  
> **关联文档**：[产品需求文档 PRD v4.0](./intellihub_prd_v4.0.md) · [动态交互架构图](./architecture/intellihub_architecture.html) · [产品使用手册](./intellihub_user_manual.md)

---

## 1. 技术栈与总体架构

| 层次 | 技术选型 | 关键说明 |
| :--- | :--- | :--- |
| **前端 SPA** | Vue 3.5 + Vite 6.4 + Vue Router 4 + `bpmn-js` | 构建产物嵌入 `backend-java/src/main/resources/static/`，零独立 Nginx 依赖 |
| **后端服务** | Spring Boot 3.3.5 + Java 17 + MyBatis-Plus + Embedded Tomcat 10 | 单端口 `8080` 统一托管 SPA、REST API 与 `/mcp/v1/**` Streamable HTTP 网关 |
| **持久化层** | MySQL 8.0（库名 `mcp_platform`） | 26 张业务与治理表，启动自动执行 `schema.sql` 与 `DataSeeder` |
| **安全体系** | HS256 JWT (`AuthSessionFilter`) + AES-256 (`CryptoService`) + SoD | 严格零信任认证，无默认用户回退，密钥加密存储与 24h 双活轮换 |
| **容器部署** | Multi-stage `Dockerfile` + `docker-compose.yml` | Node 20 构建前端 → Maven/JDK 17 打包 → Eclipse Temurin JRE 17 最小运行时 |

### 1.1 单端口 SPA 路由与缓存规格
- `SpaForwardController` 映射 `{"/", "/login", "/portal/**", "/console/**"}` 并转发至 `forward:/index.html`。
- 所有转发 HTML 响应强制携带：
  ```http
  Cache-Control: no-cache, no-store, must-revalidate
  Pragma: no-cache
  Expires: 0
  ```
- Vite 构建的 `/assets/*-<hash>.js` 与 `.css` 文件带内容哈希；前端在 `router.js` 中将门户核心页面（`PortalMarketP01`, `SkillsMarketS01S02`, `PlaygroundP04`, `MyServicesP05`, `LoginA01`）静态打入主包，并在 `main.js`（`vite:preloadError`）与 `router.js`（`router.onError`）中内置懒加载分包失效自动刷新恢复机制（15s 防循环保护）。

---

## 2. 认证、安全与加密规格

### 2.1 严格 JWT 认证过滤器（`AuthSessionFilter`）
- **白名单路径**：仅放行 `/api/v1/auth/login`、`/api/v1/auth/config`、`/api/v1/health` 及非 `/api/` 静态资源。
- **校验链**：
  1. 从 `Authorization: Bearer <token>` 或 `X-Auth-Token` 提取 JWT；
  2. `UserSessionContext.verifyToken()` 校验 HS256 签名、过期时间与 `iam_session` 表中的活跃状态（未吊销）；
  3. 查询 `iam_user` 实时状态，若为 `LOCKED` 或 `CLOSED`，立即吊销对应 `jti` 并返回 `HTTP 401`；
  4. 将当前用户上下文绑定至请求线程，响应结束后在 `finally` 块中清理。

### 2.2 敏感凭据加密（`CryptoService`）
- 通过环境变量 `MCP_CRYPTO_KEY` 派生 AES-256 密钥，加密存储 `llm_model_config.api_key_encrypted` 及敏感配置；API 返回层统一进行脱敏掩码处理。

### 2.3 MCP 网关双活密钥轮换
- 正式授权调用 `POST /api/v1/subscriptions/{id}/rotate` 时：
  1. 签发新 `mcp_live_*` 密钥并在本次响应中一次性明文返回；
  2. 将旧密钥移入 `grace_old_token` 字段并设置 24 小时过渡窗口；
  3. 网关 `/mcp/v1/{mcpCode}` 同时校验主密钥与未过期旧密钥，实现业务零中断切换。

---

## 3. 核心 REST API 与网关契约（8 大控制器）

| 控制器 | 路由前缀 | 核心能力 |
| :--- | :--- | :--- |
| `AuthIamController` | `/api/v1/auth/**`, `/api/v1/iam/**` | 4A/SMS/账密登录、登出、账号切换（演示模式）、组织/用户/角色/SoD/认证源管理 |
| `PortalController` | `/api/v1/bootstrap`, `/api/v1/market/mcps/**`, `/api/v1/subscriptions/**`, `/api/v1/playground/**`, `/mcp/v1/**` | 门户引导数据、MCP 市场、试用/正式订购、Inspector 调用、双活轮换/吊销、AI 实验场对话、JSON-RPC 2.0 网关 |
| `SkillsController` | `/api/v1/market/skills/**`, `/api/v1/skill-installs/**`, `/api/v1/console/skills/**`, `/skills/install.sh` | Skill 广场检索与多文件详情、收藏/安装/卸载、管控台提交与上下架、一键安装脚本 |
| `ProcessCenterController` | `/api/v1/portal/process-center/**` | 待办/已办/发起/抄送计数与列表、审批同意/驳回/转办/加签/抄送、审批委派管理 |
| `ConsoleController` | `/api/v1/console/**` | 机构应用、MCP 注册与状态流转、存量 API 零代码封装、工单审批与 4 步连通性探测、域名证书/网络策略、审计查询与导出 |
| `WorkflowController` | `/api/v1/workflows/**` | BPMN 2.0 流程定义 CRUD、模板克隆、XML 校验与发布激活 |
| `ModelConfigController` | `/api/v1/console/models/**`, `/api/v1/playground/models` | 大模型供应商与模型增删改查、连通性测试、默认模型设置、实验场可用模型分组列表 |
| `NotificationController` | `/api/v1/notifications/**` | 站内未读通知列表、单条标为已读、全部已读 |

---

## 4. 数据库模型总览（MySQL 8.0 · 26 张表）

### 4.1 IAM 身份与权限域（9 张表）
- `iam_org_unit`：企业组织架构树
- `iam_service_org`：服务提供/消费机构
- `iam_app`：企业接入应用（含 QPS 配额与密钥管理员）
- `iam_user`：用户账户与角色集合、状态（`ACTIVE` / `LOCKED` / `CLOSED`）
- `iam_role`：内置与自定义角色权限定义
- `iam_sod_rule`：职责分离互斥规则
- `iam_auth_provider`：4A / OIDC / SMS 外部身份源配置
- `iam_gateway_auth_config`：OAuth 2.1 / OBO 网关鉴权策略
- `iam_session`：服务端活跃 JWT 会话（支持主动吊销）

### 4.2 MCP 注册与网关治理域（7 张表）
- `mcp_service`：MCP 服务元数据、接入模式、协议、Tools Schema 与生命周期状态
- `mcp_order`：MCP 发布/授权及 Skill 上架工单
- `mcp_subscription`：试用/正式订阅凭据（含 `grace_old_token` 24h 双活字段）
- `mcp_audit_log`：全链路调用审计日志（TraceID、MessageID、耗时、状态、入参/出参）
- `legacy_api`：待封装的企业存量 REST API 目录
- `net_domain`：网关域名与 TLS 证书到期信息
- `net_policy`：网络出入站访问策略工单

### 4.3 Skill 与大模型域（4 张表）
- `skill_asset`：Skill 元数据、多文件目录树 JSON、关联 MCP、安全扫描报告与版本列表
- `skill_install`：员工已安装 Skill 记录（目标客户端、作用域、安装路径）
- `skill_star`：Skill 收藏关系
- `llm_model_config`：大模型供应商、Base URL、AES-256 加密 API Key 与默认标记

### 4.4 BPMN 流程与通知域（6 张表）
- `wf_process_def`：BPMN 2.0 流程定义 XML 与版本号
- `wf_process_instance`：运行中/已完结流程实例状态与当前节点
- `wf_task_log`：节点审批轨迹、操作人、富文本意见与耗时
- `wf_cc_record`：流程抄送与已读状态
- `wf_approval_delegation`：审批人时间段委派规则
- `sys_notification`：站内消息通知记录（关联工单号、已读状态）

---

## 5. BPMN 2.0 流程引擎规格（`BpmnWorkflowEngine`）

1. **标准模板**：内置 3 套模板（`MCP_PUBLISH` 服务发布、`MCP_GRANT` 正式授权、`SKILL_PUBLISH` 技能上架）。
2. **条件网关分流**：解析 `<bpmn:exclusiveGateway>` 出口条件表达式（如是否包含高危工具、是否联动企业 MCP），动态路由至“单签”或“机构初审 + 技术安全复核双签”。
3. **自动服务节点（ServiceTask）**：终审通过后自动执行 `mcp:serviceAction`：
   - `PUBLISH_MCP`：自动编译网关路由并将 MCP 状态置为 `PUBLISHED` 上架广场；
   - `GRANT_SUBSCRIPTION`：自动签发正式 `mcp_live_*` 订阅凭据；
   - `PUBLISH_SKILL_MARKET`：自动将 Skill 状态置为 `PUBLISHED` 上架 Skill 广场。

---

## 6. 环境变量与部署规格

| 变量名 | 默认值 | 说明 |
| :--- | :--- | :--- |
| `SERVER_PORT` | `8080` | 单端口 Web + API + MCP Gateway 监听端口 |
| `MYSQL_HOST` / `MYSQL_PORT` | `127.0.0.1` / `3306` | MySQL 8.0 地址与端口 |
| `MYSQL_DATABASE` | `mcp_platform` | 数据库名（不存在时自动创建） |
| `MYSQL_USER` / `MYSQL_PASSWORD` | `root` / 空 | 数据库凭据 |
| `APP_DEMO_MODE` | `false` | `false` 为生产严格认证模式；`true` 开启演示快捷切号 |
| `MCP_JWT_SECRET` | 必填（生产） | HS256 JWT 签名密钥 |
| `MCP_CRYPTO_KEY` | 必填（生产） | AES-256 敏感凭据加密主密钥 |
| `NOTIFY_WEBHOOK_URL` | 空 | 可选企业微信/钉钉/飞书 Webhook 通知地址 |
