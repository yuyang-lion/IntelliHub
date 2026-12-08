# 企业级内部 MCP 管理平台规格说明书（Spec v2.2 深度细化版）

> **文档版本**：v2.2（新增 IAM 认证体系 v2.1 + BPMN 2.0 可视化审批流编排引擎 v2.2）  
> **适用范围**：架构师、网关研发、控制面/前端研发、安全与运维团队  
> **关联文档**：[企业级内部 MCP 管理平台产品需求文档（PRD v2.2）](./enterprise_mcp_platform_prd.md)  

---

## 1. 架构总览与核心设计原则

平台采用**控制平面（Control Plane / Registry）与数据平面（Data Plane / MCP Gateway）彻底解耦**架构：
- **控制平面**：管理多租户组织（Org → ServiceOrg → Application）、MCP 资产元数据、存量 API 封装契约、多级审批工单、域名/TLS 证书及策略编译下发。
- **数据平面**：基于云原生网关（推荐 Higress / Envoy Wasm 或 APISIX），统一承接 **Streamable HTTP（推荐，单端点 `/mcp`）** 与 **HTTP+SSE（兼容，`/sse` + `/message`）** 流量，负责 OAuth 2.1 鉴权、OBO 令牌交换、Tool 级动态裁剪（Context Narrowing）、DLP 脱敏、限流熔断、零代码 HTTP-to-MCP 协议转换与 OpenTelemetry 埋点。

---

## 2. 全站 11 大模块技术规格详解

### 2.1 门户侧（Portal：P01–P05）
1. **`P01` MCP 广场检索服务**：基于 Elasticsearch / PostgreSQL `tsvector` + 向量语义索引双路召回，支持按分类、调用方式（Remote/Local）、协议（Streamable HTTP/SSE）、精选标识过滤；健康状态由后台 Health Probe 定时更新至 Redis（TTL 60s），前端展示绿/黄/红实时状态点。
2. **`P02` 服务详情与订购引擎**：
   - Tools Schema 存储在 `mcp_tool.input_schema` / `output_schema`（JSONB），前端根据 JSON Schema Draft 2020-12 渲染参数抽屉。
   - 自助试用采用 Redis Lua 原子计数（Key：`mcp:trial:{mcpCode}:{userId}`），过期时间与剩余次数强一致；次数耗尽后在 TTL 到期前拒绝重新申请。
   - 正式授权走状态机工单，审批通过后异步下发 ACL 规则到网关配置中心（Nacos/etcd），同步签发凭证。
3. **`P03` 工具在线测试（Tool Inspector）代理**：前端不直连后端 MCP Server，请求经由平台后端 `/api/v1/inspector/invoke` 组装标准 JSON-RPC `tools/call` 请求，携带用户所选凭证上下文经 MCP Gateway 转发，记录端到端耗时、HTTP 状态码与 `x-sg-mcp-message-id`。
4. **`P04` MCP 实验场（AI Playground）编排引擎**：后端内置轻量 MCP Client Host，支持单会话挂载最多 5 个 Remote MCP，自动拉取各 MCP 的 `tools/list` 注入大模型 Function Calling 上下文；流式 SSE 推送思考过程、Tool Call 状态卡片、HITL 确认中断事件及图表渲染数据。
5. **`P05` 我的服务与凭证轮换服务**：
   - 凭证存储采用 **KMS 信封加密 + AES-256-GCM**，数据库仅存密文与哈希（`credential_hash`），明文仅在签发或轮换瞬间展示一次。
   - **密钥轮换（Rotate）双活窗口**：点击轮换后，系统生成新密钥 `key_v2`，同时保留旧密钥 `key_v1` 为 `GRACE_PERIOD` 状态（默认 24 小时，可手动提前吊销），确保业务零中断切换。

### 2.2 管控运营侧（Console：C01–C06）
6. **`C01` 机构与应用管理**：
   - 服务机构编码规则：`3位组织码 + 2位递增流水`（全局唯一 5 位字符串）。
   - 应用编码规则：`5位机构编码 + 3位应用流水`（8 位字符串）。
   - 强制职责分离（SoD）：应用创建申请单提交人（`applicant_id`）与审批人（`approver_id`）不可为同一用户 ID；每个应用必须绑定且仅绑定 1 名主密钥管理员（可配 1 名备选）。
7. **`C02` MCP 服务生命周期引擎**：
   - 编码规则：`M + 5位机构编码 + 5位序号`（11 位，如 `M0060100021`）。
   - 变更影响面计算：已发布服务发起变更时，查询 `mcp_subscription` 表中 `status = 'ACTIVE'` 且 `grant_type = 'FORMAL'` 的全部应用列表，强制关联到变更审核单。
   - 同步补偿机制：控制面写入数据库后通过事务发件箱（Outbox）推送至网关配置中心与广场搜索索引；若同步失败标为 `SYNC_FAILED`，运维/提供方可通过「重发上架」「下发网关」触发幂等重试。
8. **`C03` 存量 API 零代码封装引擎（API-to-MCP）**：
   - 读取存量网关 API 的 OpenAPI 3.0 / Swagger 契约，自动转换 `path/query/body` 参数为 MCP `inputSchema`，并将 `method + path + baseUrl + headerMapping` 编译为声明式网关转换规则下发至 MCP Gateway。
   - 制品打包模式：基于预置的标准化 MCP Adapter 基础镜像 + 自动生成的 `mcp-config.yaml`，打包为 `.tar.gz`/`.zip` 上传对象存储并自动触发安全扫描任务，生成扫描报告链接。
9. **`C04` 审批与自动化连通性验证引擎**：
   - 统一工单表按 `order_type` 分发：`PUBLISH`（发布）、`LIST`（上架）、`UNLIST`（下架）、`CHANGE`（变更）、`SUBSCRIBE`（正式授权）、`NET_POLICY`（网络策略）。
   - **一键连通性探测（Gateway Probe）**：平台调用网关内部探测接口，依次执行 4 步检查并返回结构化报告：① DNS/TCP/TLS 证书握手 → ② MCP `initialize` 协议握手 → ③ `ping` 心跳 → ④ `tools/list` 契约拉取与 Schema 合法性校验。
10. **`C05` 域名、TLS 证书与网络策略管理**：
    - 证书上传后后端使用 X.509 解析库自动提取 `CN/SAN`、`Issuer`、`NotBefore`、`NotAfter`、算法强度（强制 RSA ≥ 2048 或 ECDSA ≥ P-256），定时任务每日扫描并在到期前 30/15/7 天推送告警。
    - 平台标准泛域名私钥下载强制走审批工单 + 水印/操作审计留痕。
11. **`C06` 可观测与全链路审计中心**：
    - 网关通过 OpenTelemetry OTLP 上报 Metrics（Prometheus）与 Traces/Logs（ClickHouse）。
    - 审计日志落库前执行 DLP 脱敏插件（手机号、身份证号、银行卡、Bearer Token、密码字段自动掩码），热存 90 天 + 冷归档 ≥ 180 天。

---

## 3. 核心 REST API 接口契约

| 模块 | Method & Path | 说明 | 权限角色 |
| :--- | :--- | :--- | :--- |
| 广场检索 | `GET /api/v1/market/mcps` | 分页检索已上架 MCP（支持 `q`, `categoryId`, `invokeMode`, `transport`, `featured`, `sort`） | 全部登录用户 |
| 服务详情 | `GET /api/v1/market/mcps/{mcpCode}` | 获取服务详情、Tools Schema、文档列表及当前用户授权态 | 全部登录用户 |
| 自助试用 | `POST /api/v1/subscriptions/trial` | 申请试用（入参 `mcpCode`），返回专属 Endpoint、Token、过期时间与次数 | 全部登录用户 |
| 正式授权 | `POST /api/v1/subscriptions/formal` | 提交正式授权工单（`mcpCode`, `appCode`, `allowedTools[]`, `expireMonths`, `reason`） | 机构成员 |
| 密钥轮换 | `POST /api/v1/subscriptions/{id}/rotate` | 生成新凭证并开启旧凭证 24h 过渡期（仅返回一次新明文） | 密钥管理员 |
| 凭证吊销 | `POST /api/v1/subscriptions/{id}/revoke` | 立即吊销凭证并秒级同步网关拒绝访问 | 密钥管理员/超管 |
| 工具单测 | `POST /api/v1/inspector/invoke` | 代理调用 MCP Tool（`mcpCode`, `subscriptionId`, `toolName`, `arguments`） | 已授权用户 |
| 实验场对话 | `POST /api/v1/playground/chat/stream` | SSE 流式对话（`sessionId`, `modelId`, `mcpCodes[]`, `messages[]`） | 全部登录用户 |
| 注册/草稿 | `POST /api/v1/console/mcps` | 新增 MCP（`action: DRAFT / SUBMIT`） | 服务提供者 |
| 自动探测 | `POST /api/v1/console/mcps/probe-tools` | 网关探测后端 URL 自动拉取 `tools/list` 填充表单 | 服务提供者/运维 |
| API 封装 | `POST /api/v1/console/wrappers` | 选择存量 API 批量生成托管路由或引擎制品包 | 服务提供者 |
| 工单审批 | `POST /api/v1/console/orders/{orderNo}/decision` | 审批通过/驳回（校验 `applicant_id != current_user_id`） | 审核员/管理员 |
| 连通验证 | `POST /api/v1/console/orders/{orderNo}/verify` | 触发网关 4 步连通性探测并写入验证结果 | 平台运维 |
| 审计检索 | `GET /api/v1/console/audit/logs` | 多维检索全链路调用审计日志（支持按 `traceId`, `messageId`, `mcpCode`, `appCode`） | 管理员/提供方 |

---

## 4. 网关动态路由与错误码规范

### 4.1 网关下发路由配置结构（JSON 示例）
```json
{
  "mcpCode": "M0060100021",
  "transport": ["STREAMABLE_HTTP", "SSE"],
  "upstream": {
    "protocol": "HTTPS",
    "timeoutMs": 15000,
    "endpoints": ["https://order-00601001.app.corp.internal:8443/mcp"],
    "maxQps": 500
  },
  "auth": {
    "mode": "OAUTH21_OR_BEARER",
    "identityPassThrough": "OBO_TOKEN_EXCHANGE"
  },
  "toolsPolicy": [
    { "name": "order-business-query", "risk": "READ_ONLY", "dlpMask": true },
    { "name": "account-balance-adjust", "risk": "HIGH_RISK", "requireHitl": true }
  ]
}
```

### 4.2 统一错误码规范

| HTTP 状态码 | 业务错误码 | 场景说明 | 客户端/前端处理建议 |
| :---: | :--- | :--- | :--- |
| `401` | `MCP_AUTH_REQUIRED` | 未携带 Token 或 Token 过期（附带 `WWW-Authenticate` RFC 9728 头） | 触发 OAuth 2.1 登录或提示刷新/轮换凭证 |
| `403` | `MCP_TOOL_FORBIDDEN` | 尝试调用不在 `allowed_tools` 白名单内的工具 | 提示无该工具权限，引导发起增权申请 |
| `403` | `MCP_HITL_REQUIRED` | 高危工具未携带人工确认令牌 | 前端实验场弹出人工二次确认卡片 |
| `429` | `MCP_TRIAL_QUOTA_EXCEEDED` | 试用次数耗尽或超过应用峰值 QPS 限流 | 展示剩余等待时间或引导申请正式授权/扩容 |
| `502` | `MCP_UPSTREAM_UNAVAILABLE` | 后端 MCP Server 不可达或 TLS 证书校验失败 | 触发告警并在广场标记服务异常 |
| `504` | `MCP_UPSTREAM_TIMEOUT` | 后端工具执行超过配置的 `timeoutMs` | 返回 `x-sg-mcp-message-id` 供提供方排查 |

---

## 5. 登录、企业级组织、账户与用户认证体系（IAM 技术规格 v2.1 新增）

### 5.1 三层统一认证架构（人 → 门户 / 客户端 → 网关 / 网关 → 下游）

为彻底打通企业身份中心与 MCP 协议安全规范，平台建立**三层解耦认证体系**：

```mermaid
sequenceDiagram
    participant User as 企业员工 / AI 客户端
    participant Portal as MCP 门户 / 管控台
    participant IdP as 企业 IdP (4A / OIDC / SAML)
    participant GW as MCP Gateway (Resource Server)
    participant Backend as 后端 MCP Server / 存量 API

    Note over User,IdP: 第一层：人-门户登录认证 (SSO / 4A / 短信兜底)
    User->>Portal: 访问门户 / 管控台
    Portal-->>User: 重定向至企业 4A / OIDC 登录页 (或展示短信/密码登录)
    User->>IdP: 完成 SSO / MFA 认证
    IdP-->>Portal: 返回 ID Token + Access Token (含 4A 主账号/组织/角色)
    Portal-->>User: 签发平台短效 JWT (15min) + HttpOnly Refresh Token

    Note over User,GW: 第二层：AI 客户端-MCP 网关认证 (OAuth 2.1 + RFC 9728)
    User->>GW: 请求 /mcp/v1/{mcpCode} (无凭证)
    GW-->>User: 401 + WWW-Authenticate (/.well-known/oauth-protected-resource)
    User->>IdP: OAuth 2.1 + PKCE (S256) 或 Client Credentials 获取 Token
    User->>GW: 携带 Bearer Token 发起 tools/list 或 tools/call

    Note over GW,Backend: 第三层：网关-下游后端认证 (OBO 令牌交换 / 凭证隔离)
    GW->>GW: 校验 Token、RBAC/ABAC 与 Tool 白名单裁剪
    GW->>IdP: OBO Token Exchange (换取受控下游短效令牌，严禁透传原始主 Token)
    GW->>Backend: 携带受控令牌 + 注入 x-sg-mcp-app-code / x-sg-mcp-user-id / traceparent
```

### 5.2 登录与会话安全规范
1. **多模式登录支持**：
   - **主路径（生产推荐）**：企业 **SSO / OIDC / SAML 2.0 / 4A 主从账号单点登录**，支持从能力中台门户或 OA 系统免密单点跳转。
   - **辅路径（测试/应急兜底）**：手机号 + 短信验证码 + 图形验证码登录；账号密码登录（强制复杂度校验，密码传输加密，落库 Argon2id/BCrypt）。
2. **会话与风控机制**：
   - Access Token（JWT RS256，有效期 15–30 分钟）+ Refresh Token（HttpOnly + Secure + SameSite=Strict，有效期 8 小时，支持滑动续期）。
   - 连续登录失败 5 次自动锁定账户 15 分钟；支持单用户最大并发会话数配置（默认 3 端）及管理员在 `I04` 在线会话表中**强制踢出（即时吊销 Refresh Token 并将 JTI 写入 Redis 黑名单）**。
   - 高危管理操作（如轮换生产密钥、修改 IdP 配置、批量销户）支持触发 **MFA 二次核验（短信验证码 / TOTP 动态口令）**。

### 5.3 企业级组织管理技术规格（多级组织树 + 服务机构映射）
1. **多级行政组织树（`SYS_ORG_UNIT`）**：
   - 支持无限层级树形结构（典型 4 级：集团总部 → 省公司/专业公司/直属单位 → 业务部门 → 研发团队），使用 `org_path`（物化路径如 `/000/006/00601/`）实现 O(1) 子树权限查询。
   - 支持对接企业 **OA / HR / LDAP / SCIM 2.0** 定时增量同步（默认每日 02:00，支持手动触发立即同步），同步冲突以企业主数据为准。
2. **行政组织与服务机构（ServiceOrg）映射**：
   - 一个行政组织/部门可关联 **1 至 N 个服务机构（5 位机构编码 = 3 位组织码 + 2 位流水）**；服务机构作为能力提供/消费与网关隔离的逻辑租户单元。
   - 数据隔离模型（Data Scope）：支持 `ALL`（全平台）、`ORG_TREE`（本组织及下级）、`SERVICE_ORG`（仅本服务机构）、`SELF`（仅本人创建）四级数据权限过滤，所有查询 SQL 自动注入数据域条件。

### 5.4 账户管理与 4A 主从账号生命周期规范
1. **主从账号绑定模型**：
   - 支持 **4A 主账号（全局唯一工号）** 绑定 **平台应用从账号**（建议格式：`主账号_序号`），并与所属服务机构、角色列表关联。
   - 新创建服务机构同步至企业统一账号平台存在 T+1 延迟时，系统在开户/建应用入口显式校验并给出友好引导提示。
2. **账户全生命周期状态机**：
   - `PENDING_APPROVAL`（开户审批中）→ `ACTIVE`（正常）↔ `LOCKED`（失败锁定/手动冻结）→ `EXPIRED`（到期自动冻结，账号与角色有效期**强制 ≤ 1 年**，到期前 30/15/7 天自动发续期提醒）→ `CLOSED`（销户/离职回收）。
   - **离职/销户联动回收**：账户销户或 HR 同步离职状态时，系统自动执行：① 强制踢出所有在线会话；② 立即吊销该用户所有个人试用 MCP 凭证；③ 若该用户为某应用的唯一主密钥管理员，阻断直接销户并强制要求先完成**密钥管理员交接**。

### 5.5 RBAC + ABAC 与职责分离（SoD）策略引擎
- **四级权限粒度**：菜单可见性（Menu）→ 页面操作按钮（Action/Button）→ 后端 REST API（Endpoint）→ 数据域（Data Scope）+ MCP Tool 级白名单（ABAC）。
- **内置职责分离（SoD）互斥规则表**：
  1. `SOD-001`：**申请与审批互斥**（同一工单的 `applicant_id` 严禁等于 `approver_id`，包括应用创建、MCP 发布/上架/变更、正式授权）。
  2. `SOD-002`：**密钥管理与研发提交分离（可配强制）**（生产高敏机构可开启“服务提供者”与“应用密钥管理员”互斥告警）。
  3. `SOD-003`：**安全审计员独立只读**（审计员仅可查看与导出全链路日志，禁止修改任何业务配置或删除审计记录）。

### 5.6 IAM 新增核心数据表与 REST API 契约

| 表名 | 核心字段 | 说明 |
| :--- | :--- | :--- |
| `SYS_ORG_UNIT` | `org_id`, `parent_id`, `org_code(3位)`, `org_name`, `org_path`, `source(OA/LOCAL)`, `status` | 企业多级行政组织架构树 |
| `SYS_USER` | `user_id`, `emp_no`, `name`, `phone_enc`, `email`, `org_id`, `master_4a_id`, `status`, `expire_at` | 企业用户主表（手机号加密存储） |
| `SYS_ACCOUNT_BINDING` | `id`, `user_id`, `sub_account`, `service_org_code`, `provider_id`, `expire_at`, `sync_status` | 4A 从账号与服务机构绑定表 |
| `SYS_ROLE` | `role_id`, `role_code`, `role_name`, `data_scope`, `permissions_json`, `is_builtin`, `sod_conflicts_json` | 角色定义与四级权限/互斥规则 |
| `SYS_USER_ROLE` | `id`, `user_id`, `role_id`, `service_org_code`, `valid_from`, `valid_to(≤1年)` | 用户-角色-机构授权及有效期表 |
| `SYS_AUTH_PROVIDER` | `provider_id`, `type(OIDC/SAML/4A/LDAP)`, `issuer_url`, `client_id`, `secret_enc`, `enabled` | 企业身份源与认证协议配置表 |
| `SYS_USER_SESSION` | `session_id`, `user_id`, `login_type`, `ip`, `device`, `created_at`, `last_active_at`, `revoked` | 活跃会话表（支持强制踢出） |

**新增 IAM REST API**：
- 认证登录：`POST /api/v1/auth/login`（密码/短信）、`GET /api/v1/auth/sso/{providerId}/authorize`、`POST /api/v1/auth/sso/callback`、`POST /api/v1/auth/refresh`、`POST /api/v1/auth/logout`、`POST /api/v1/auth/mfa/verify`
- 组织管理：`GET /api/v1/iam/orgs/tree`、`POST /api/v1/iam/orgs`、`POST /api/v1/iam/orgs/sync-hr`、`POST /api/v1/iam/orgs/{orgId}/bind-service-org`
- 账户管理：`GET /api/v1/iam/users`、`POST /api/v1/iam/users`、`PUT /api/v1/iam/users/{id}/status`（冻结/解锁）、`POST /api/v1/iam/users/{id}/offboard`（离职交接与销户）、`POST /api/v1/iam/users/{id}/roles`（分配角色与有效期）
- 角色与认证配置：`GET/PUT /api/v1/iam/roles`、`GET/PUT /api/v1/iam/providers`、`GET /api/v1/iam/sessions`、`DELETE /api/v1/iam/sessions/{sessionId}`（强制踢出）

---

## 6. MCP 插件创建后 BPMN 2.0 可视化审批流编排与执行引擎（v2.2 新增）

为解决 MCP 插件创建后审批路径固化、无法按机构/业务线/高危等级动态调整的问题，平台在管控侧新增 **`C07` BPMN 2.0 审批流程设计器** 与轻量级流程执行引擎，打通 **「`C02` 创建/提交 MCP → BPMN 2.0 流程实例化 → `C04` 多级可视化审批与自动探测 → 网关同步上架」** 的完整闭环。

### 6.1 架构设计与开源选型（`bpmn-io/bpmn-js`）

- **前端可视化建模引擎**：采用 GitHub 行业标准开源库 **[bpmn-io/bpmn-js](https://github.com/bpmn-io/bpmn-js)**（Camunda 维护），严格兼容 **OMG BPMN 2.0 XML** 规范。
  - **零构建兼容**：引入 `bpmn-js` 官方预构建 UMD 产物（`bpmn-modeler.production.min.js`、`diagram-js.css`、`bpmn.css`），支持本地离线 vendor 部署或 CDN 加载，保持平台轻量级架构。
  - **定制属性面板**：基于原生 JS 封装右侧业务属性面板，直接读取平台 IAM 角色（`SYS_ROLE`）、用户（`SYS_USER`）、组织架构（`SYS_ORG_UNIT`）及 MCP 元数据字段，无需用户手写 XML 或脚本表达式。
  - **标准互操作**：支持标准 `.bpmn` XML 一键导入/导出，未来演进至重型流程引擎时可无缝部署至 **Flowable / Camunda / Activiti / bpmn-server**。
- **后端轻量执行引擎**：在控制面内置 BPMN 2.0 XML 解析与状态机执行器，支持流程定义多版本管理、作用域路由匹配、排他/并行网关求值、SoD 职责分离校验、系统自动任务回调及在途实例快照隔离。

### 6.2 支持的 BPMN 2.0 元素与平台扩展属性（`mcp:` 命名空间）

| BPMN 2.0 标准元素 | 业务语义 | 平台扩展属性（`mcp:*`）与执行逻辑 |
| :--- | :--- | :--- |
| `bpmn:StartEvent` | 流程启动 | 绑定触发时机：`MCP_CREATE_PUBLISH`（插件创建/发布审批）、`MCP_CHANGE`（变更审批）、`MCP_SUBSCRIBE`（正式授权审批） |
| `bpmn:UserTask` | 人工审批节点 | `mcp:assigneeType`（`ROLE` / `USER` / `ORG_LEADER`）；`mcp:assigneeValue`（如 `ORG_ADMIN`, `TECH_REVIEWER`, `OPS_VERIFIER` 或具体 `userId`）；`mcp:approvalMode`（`SINGLE` 单人或签 / `ALL` 多人会签 / `MAJORITY` 多数通过）；`mcp:enforceSoD`（强制 `SOD-001` 申请与审批分离，默认 `true`）；`mcp:slaHours`（超时提醒时限，默认 24h） |
| `bpmn:ServiceTask` | 系统自动任务 | `mcp:serviceAction`：`GATEWAY_PROBE`（自动执行 4 步网关连通性探测）、`SECURITY_SCAN`（Local 制品安全扫描核验）、`SYNC_GATEWAY`（自动编译路由下发 MCP Gateway）、`PUBLISH_MARKET`（自动上架至 MCP 广场）、`NOTIFY_WEBHOOK`（企微/邮件通知） |
| `bpmn:ExclusiveGateway` | 排他条件网关 | 按出边 `bpmn:conditionExpression` 求值分流，支持变量：`mcp.invokeMode`（`REMOTE`/`LOCAL`）、`mcp.hasHighRiskTool`（布尔）、`mcp.categoryId`、`mcp.orgCode`、`mcp.toolCount`；支持配置 `default` 默认流向 |
| `bpmn:ParallelGateway` | 并行分叉/汇聚网关 | 支持技术审核（`TECH_REVIEWER`）与运维连通验证（`OPS_VERIFIER`）并行执行，全部分支通过后在汇聚网关放行 |
| `bpmn:EndEvent` | 流程结束 | 正常结束触发 `mcp.status = PUBLISHED` 及后续上架/同步动作；任一人工节点驳回或自动探测失败时终止当前流转并将 MCP 回退至 `REJECTED` / `CREATED` |

### 6.3 多用户 / 多机构流程定制与路由匹配策略

平台支持不同层级用户按权限范围定制和调整 MCP 插件审批流程，插件创建提交时按**就近覆盖优先级**自动匹配生效流程：

```mermaid
flowchart LR
    A["C02 创建并提交 MCP 插件"] --> B{"路由匹配生效 BPMN 流程"}
    B -->|"1. 优先"| C["用户/应用级自定义流程 (USER/APP)"]
    B -->|"2. 次之"| D["所属服务机构流程 (ORG)"]
    B -->|"3. 再次"| E["MCP 业务分类流程 (CATEGORY)"]
    B -->|"4. 兜底"| F["平台全局默认流程 (GLOBAL)"]
    C & D & E & F --> G["锁定 XML 快照生成 WF_PROCESS_INSTANCE"]
    G --> H["按 BPMN 节点流转 (C04 审批 & ServiceTask 自动执行)"]
```

- **安全底线约束（Guardrails）**：用户或机构自定义流程发布时，后端静态校验器强制检查：① 拓扑完整性（唯一开始节点、至少一个结束节点、无孤立节点/死循环）；② 所有 `UserTask` 必须配置有效审批人/角色且不可关闭 `SOD-001`；③ 若作用域覆盖含 `HIGH_RISK` 工具的 MCP，**必须包含 `TECH_REVIEWER` 或 `PLATFORM_ADMIN` 审批节点**，防止低权限用户私自删除安全审批环节。
- **多版本与在途实例隔离**：每次发布生成递增版本号（`v1`, `v2`, ...）；流程修改后仅影响新提交的 MCP 插件，**已在途审批单严格按照创建时固化的 `bpmn_xml_snapshot` 继续执行**。

### 6.4 审批流新增数据表与 REST API 契约

| 表名 | 核心字段 | 说明 |
| :--- | :--- | :--- |
| `WF_PROCESS_DEF` | `id`, `process_key`, `name`, `scope_type(GLOBAL/ORG/CATEGORY/USER)`, `scope_id`, `trigger_event`, `version`, `is_default`, `status(DRAFT/ACTIVE/ARCHIVED)`, `bpmn_xml`, `created_by`, `updated_at` | BPMN 2.0 流程定义与多版本表 |
| `WF_PROCESS_INSTANCE` | `instance_id`, `order_no`, `mcp_code`, `process_def_id`, `process_version`, `bpmn_xml_snapshot`, `current_node_ids`, `completed_node_ids`, `context_json`, `status(RUNNING/APPROVED/REJECTED)`, `started_at`, `ended_at` | 审批流程运行实例表（关联 `C04` 工单） |
| `WF_TASK_LOG` | `task_id`, `instance_id`, `node_id`, `node_name`, `node_type`, `assignee_id`, `assignee_name`, `decision(APPROVE/REJECT/AUTO_PASS/AUTO_FAIL)`, `comment`, `created_at`, `completed_at` | 流程节点审批与自动任务执行轨迹表 |

**新增 BPMN 2.0 审批流 REST API**：

| 模块 | Method & Path | 说明 | 权限角色 |
| :--- | :--- | :--- | :--- |
| 流程列表 | `GET /api/v1/workflows` | 按作用域（个人/机构/全局）、触发场景检索流程定义列表 | 管控侧登录用户 |
| 流程详情 | `GET /api/v1/workflows/{id}` | 获取流程元数据、历史版本与完整 BPMN 2.0 XML | 管控侧登录用户 |
| 新建/克隆 | `POST /api/v1/workflows` | 新建流程草稿或基于现有模板/导入 `.bpmn` 创建 | 提供者/机构管理员/超管 |
| 保存设计 | `PUT /api/v1/workflows/{id}` | 更新画布 BPMN 2.0 XML、节点属性与作用域配置 | 创建人/机构管理员/超管 |
| 校验拓扑 | `POST /api/v1/workflows/validate` | 校验 BPMN 2.0 拓扑连通性、条件表达式与安全底线规则 | 创建人/机构管理员/超管 |
| 发布启用 | `POST /api/v1/workflows/{id}/publish` | 校验通过后发布为新版本（`ACTIVE`），支持设为作用域默认流程 | 机构管理员/超管（个人流可自发布） |
| 流程轨迹 | `GET /api/v1/console/orders/{orderNo}/workflow-trace` | 返回工单绑定的 BPMN XML 快照、已完成/当前/待办节点 ID 与审批轨迹 | 审核员/申请人/管理员 |

---

## 7. 门户侧个人流程中心规格（`P06`，v2.3 新增）

### 7.1 定位、入口与隔离原则
- **入口位置**：在门户侧（`P01` MCP 广场、`S01` Skill 广场、`P04` AI 实验场、`P05` 我的服务与凭证）顶部导航栏新增 **「流程中心」** 一级菜单项（路由 `/portal/process-center`，附带当前用户未读待办数红色角标）。
- **本人数据隔离原则（Self-Only Data Isolation）**：
  - `C04` 管控台面向管理员，管理全平台/全机构工单与网关探测运维；
  - `P06` 流程中心面向**全员个人视角**，接口层强制按当前登录人 `currentUser.userId` 过滤，用户仅可见与自己相关的 6 类流程事务（新建事项 / 我的待办 / 抄送我的 / 我的已办 / 我发起的 / 委托设置）。

### 7.2 六大子模块核心产品逻辑与状态机约束

| 子模块 | 数据过滤与分组规则 | 专属列表字段 | 核心操作与状态机规则 |
| :--- | :--- | :--- | :--- |
| **新建事项** | 事项权限体系与菜单权限体系保持一致，仅展示当前登录人有权限发起的流程表单/表单/数据列表 | 事项名称、分类、支持搜索当前登录人可见的新建事项 | 发起 MCP 正式授权、MCP 发布/变更、Skill 上架审批等 |
| **我的待办** | `status = 'PENDING'` 且命中当前用户（或受托人）为活跃节点审批人（受 `SOD-001` 约束不可自审）；支持按 **流程分组 / 创建人分组 / 申请人部门分组**，支持 **已读 / 未读** 分组筛选 | `标题`（弱化独立单据号列，将表单编号拼接至标题中）、`流程名称`、`当前节点`、`创建时间`（**抵达当前节点的时间**）、`发起人` | 模糊搜索（标题/流程名称/申请人）、高级搜索弹窗（单号/标题/流程名称/发起人/创建人部门/应用名称/创建时间段）、点击人员头像弹出只读个人名片、快捷/批量审批 |
| **抄送我的** | `cc_user_ids` 包含当前用户；支持按 **流程分组 / 创建人分组 / 申请人部门分组**；支持 **全部 / 已读 / 未读** 分组，红色角标仅统计**未读数量** | 同「我的待办」并增加 `抄送人`、`抄送时间` | 点击未读项打开详情后自动转为【已读】；高级搜索额外支持按**抄送时间段**检索 |
| **我的已办** | `wf_task_log` 中 `assignee_id = currentUser.userId` 的历史办理记录；支持按**状态分组/筛选**（作废/恢复/暂停/通过/超时审批/跳过/撤回/超时跳过） | `标题`、`流程名称`、`审批节点`、`处理人`、`处理时间`、`状态` | 状态标准展示映射：通过→`已同意`、驳回→`已驳回`、撤回→`已撤回`、加签→`已加签`、转办→`已转办`、沟通→`已沟通`、作废→`已作废`、复活→`复活` |
| **我发起的** | `applicant_id = currentUser.userId` 的全部流程实例 | `标题`、`流程名称`、`当前节点`、`当前节点处理人`（单人/多人）、`结束时间`、`流程状态`（`进行中`/`完成`/`作废`/`草稿`/`撤回`）、`操作` | **催办**（催促办理）；**撤回**（**仅第一个节点尚未审批通过时可撤回，已有节点审批通过则禁止撤回**）；**抄送**；**跟踪**（查看 BPMN 2.0 实时轨迹）；**作废**（**仅状态为【草稿】或【撤回】时可作废**）；状态为【草稿】/【撤回】打开表单必须提供【提交】按钮 |
| **委托设置** | `delegator_id = currentUser.userId` 的审批委托规则 | 代理人、委托流程范围、生效起止时间、状态 | 新增 / 编辑 / 启停 / 删除个人委托规则 |

### 7.3 数据表扩展与 REST API 契约

- **`mcp_order` 扩展字段**：
  - `process_name` (`VARCHAR(160)`)：流程表单名称（如 `MCP 正式授权申请`、`MCP 发布与变更审批`、`Skill 上架审批`）
  - `applicant_dept` (`VARCHAR(120)`)：申请人部门名称（支撑按部门分组与高级搜索）
  - `current_node_name` (`VARCHAR(120)`)：当前审批节点名称
  - `current_assignees_json` (`TEXT`)：当前节点处理人列表（JSON）
  - `node_arrived_at` (`VARCHAR(32)`)：抵达当前节点的时间
  - `ended_at` (`VARCHAR(32)`)：流程结束时间
  - `flow_status` (`ENUM('DRAFT','RUNNING','COMPLETED','WITHDRAWN','VOIDED')`)：我发起的流程状态（对应草稿/进行中/完成/撤回/作废）
  - `first_node_approved` (`TINYINT(1) DEFAULT 0`)：首节点是否已审批通过（用于「撤回」规则强校验）
  - `read_user_ids_json` (`TEXT`)：已读用户 ID 集合（支撑待办/抄送已读未读状态与红点统计）
- **新增表 `wf_cc_record`（抄送记录表）**：`id`, `order_no`, `cc_from_id`, `cc_from_name`, `cc_to_id`, `cc_to_name`, `is_read`, `cc_at`
- **新增表 `wf_approval_delegation`（个人委托设置表）**：`id`, `name`（代理简称/名称）, `delegator_id`, `delegator_name`, `delegatee_id`, `delegatee_name`, `delegate_type`（`ALL` 全部 / `PARTIAL` 部分）, `scope_types_json`, `start_at`, `end_at`, `enabled`（`1` 启动 / `0` 禁用）, `description`（描述 ≤ 100 字）, `created_at`
- **新增字段（表单详情与密级）**：`mcp_order` 新增 `security_level`（`PUBLIC` 公开 / `SECRET` 秘密 / `CONFIDENTIAL` 机密 / `TOP_SECRET` 绝密，默认 `PUBLIC`）与 `form_data_json`（结构化双列键值表单快照）。

### 7.4 流程表单详情页规格（弹窗 / 全屏 + 可收起审批历史）
- **展示形态**：点击流程中心任意数据行，以居中大弹窗打开表单详情；右上角提供 **「全屏切换」** 按钮支持无缝切入全屏视图（并支持右上角 `⇥` 按钮一键**收起/展开右侧审批历史时间轴**，最大化表单阅读宽度）。
- **头部操作区**：单据完整标题、**密级下拉选择器**（`公开` / `秘密` / `机密` / `绝密`）、红色 **「驳回」**、绿色 **「通过」**、全屏与关闭按钮。
- **表单主体区**：
  - 顶部单号胶囊（`单号：MAU9361936`）+ **申请人信息抬头**（头像、姓名、邮箱、所属部门[悬停气泡显示完整组织路径]、联系电话）+ **倾斜圆形状态印章**（`审批中` / `已通过` / `已驳回`）+ **单据二维码**（含单号编码，支持扫码查看/核验）；
  - **分节双列结构化键值表格**（如 `▎ 申请基本信息`、`▎ 授权能力与安全基线`，4 列双栏表格，浅灰字段名 + 白底字段值，支持跨列多行备注）。
- **右侧可收起审批历史时间轴**：
  - 顶部支持切换 `审批记录` 与 `BPMN 流程进度`；
  - 纵向时间轴倒序展示每个节点的处理状态胶囊（`发起` / `通过` / `驳回` / `结束`）、处理时间、审批人头像与岗位、审批意见；底部固定 `驳回` / `审批` 快捷栏。

**新增流程中心 REST API**：

| 模块 | Method & Path | 说明 | 权限与隔离 |
| :--- | :--- | :--- | :--- |
| 角标统计 | `GET /api/v1/portal/process-center/counts` | 返回当前用户的 `todo`（未读待办）、`ccUnread`（未读抄送）、`done`、`initiated` 计数 | 强制按 `currentUser.userId` |
| 新建事项清单 | `GET /api/v1/portal/process-center/templates` | 按当前登录人菜单/角色权限返回可发起的流程表单清单，支持关键词搜索 | 与菜单权限体系一致 |
| 流程列表查询 | `GET /api/v1/portal/process-center/list` | 参数：`tab(todo/cc/done/initiated)`、`groupBy(process/creator/dept/status)`、`readStatus(all/read/unread)`、`q`、高级搜索参数（`orderNo`/`title`/`processName`/`applicant`/`dept`/`appName`/`startAt`/`endAt`/`ccStartAt`/`ccEndAt`）、`page`、`pageSize` | 强制按 `currentUser.userId` 隔离 |
| 标记已读 | `POST /api/v1/portal/process-center/{orderNo}/read` | 点击待办或未读抄送时自动转为已读并扣减未读红点 | 仅更新当前用户已读状态 |
| 办理/催办/撤回/作废/抄送 | `POST /api/v1/portal/process-center/{orderNo}/action` | 支持 `APPROVE`/`REJECT`/`TRANSFER`/`ADD_SIGN`/`COMMUNICATE`/`URGE`/`WITHDRAW`/`VOID`/`CC`/`RESUBMIT`；后端强校验 `SOD-001`、首节点未过才可撤回、仅草稿/撤回可作废 | 校验当前用户操作权限 |
| 人员只读名片 | `GET /api/v1/portal/users/{userId}/card` | 返回员工头像、姓名、只读签名、账号、邮箱 | 登录用户可查 |
| 委托设置管理 | `GET/POST /api/v1/portal/process-center/delegations`、`POST .../toggle` | 管理当前登录人的个人委托规则 | 仅限 `delegator_id = currentUser.userId` |





---

## 8. v2.3 平台安全基线、C09 模型配置管理与多账号并发架构规格（2026-12-07 增补）

### 8.1 并发多账号认证上下文（Bearer Token 隔离）
- 后端通过 `AuthSessionFilter` + `UserSessionContext`（`ThreadLocal` + `ConcurrentHashMap<token, userId>`）解析请求头 `Authorization: Bearer <token>`，彻底消除全局单例登录态冲突，支持多浏览器/多标签页并发登录不同角色。
- `POST /api/v1/auth/switch-user` 支持实时切换当前会话绑定账号并返回更新后的 `sessionToken`。
- 登出、强制踢下线（`kick`）、冻结（`LOCKED`）、重置密码（`reset-password`）均同步吊销该用户所有活跃 Token。

### 8.2 密码与密钥加密存储基线
- **账户密码（`iam_user.password` / `must_change_password`）**：采用 JDK 17 标准 `PBKDF2WithHmacSHA256`（100,000 次迭代 + 16 字节随机盐）存储；`I02` 重置密码接口 `POST /api/v1/iam/users/{uid}/reset-password` 默认重置为 `12345678` 并标记 `mustChangePassword = true`，首次密码登录强制调用 `POST /api/v1/auth/change-password`（校验 ≥ 8 位且同时含字母和数字）。
- **大模型 API Key（`llm_model_config.api_key`）**：采用 `AES/GCM/NoPadding`（256-bit 密钥源自环境变量 `MCP_CRYPTO_KEY` + 12 字节随机 IV，`enc:v1:` 前缀）加密落库，仅在 `P04 AI 实验场` 真实请求上游 LLM 时内存中解密。

### 8.3 C09 模型配置管理与 P05/P06 数据隔离
- `C09`（`ModelConfigController`）支持 OpenAI 兼容与 Anthropic 协议的真实模型配置管理、`/models` 实时拉取与启停控制；写接口实施 RBAC 拦截（仅 `PLATFORM_ADMIN` / `ORG_ADMIN`）。
- `P05 我的服务与凭证`（`GET /api/v1/subscriptions` 与 `/api/v1/bootstrap` 统计）严格按当前登录人 `userId` 隔离。
- `P06 流程中心` 正式授权申请（`SUBSCRIBE`）统一绑定标准两级 BPMN 2.0 审批流（`机构管理员初审 [ORG_ADMIN]` → `技术安全复核 [TECH_REVIEWER]`）；支持驳回重提同步重置 `wf_process_instance` 状态机、真实转办（`mcp_order.transferred_to_id` + 禁止转办给申请人 `SOD-001`）、委托生效时间窗与环形委托冲突检测、以及催办写入 `mcp_audit_log`。

### 8.4 单端口生产部署
- 通过 `SpaForwardController` 将 Vue Router 历史路径（`/login`、`/portal/**`、`/console/**`）转发至 `static/index.html`，执行 `scripts/build-and-start.sh` 即可将 `frontend-vue/dist` 打包进 Spring Boot 可执行 JAR，单端口 `8080` 同时提供前端 SPA 与后端 API。
