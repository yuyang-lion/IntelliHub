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

**智枢（IntelliHub）** 是一套面向企业生产环境的 **AI 能力统一治理与零信任网关平台**，将分散在组织内的 **MCP（Model Context Protocol）服务、虚拟聚合 MCP（岗位能力包 / vMCP）、AI Skill（`SKILL.md`）与企业级 CLI 工具** 纳入同一套「注册发现 → 审批上架 → 零信任网关调用 → 运行时内容防护 → 全链路追踪与审计」闭环。

平台基于 **Vue 3 + Spring Boot 3 + Java 17 + MyBatis-Plus + MySQL 8.0 + bpmn-js** 构建，采用 **单端口（`8080`）内嵌交付** 与 **全栈 6 国语言自动探测** 架构，开箱即用。

> 📌 各版本的详细新增能力与演进记录请查阅 **[GitHub Releases](https://github.com/yuyang-lion/IntelliHub/releases)**。

---

## 平台核心功能

### 1. 四位一体 AI 能力中心与市场
- **MCP 能力广场与标准网关**：统一纳管 Remote（Streamable HTTP / SSE）与 Local（STDIO）MCP 服务，原生兼容 JSON-RPC 2.0 协议，提供在线工具调测（Tool Inspector）、自助试用、正式授权申请及一键生成 AI IDE 接入配置。
- **虚拟聚合 MCP（岗位能力包 / vMCP）**：按岗位或角色将原生 MCP、存量 API 代理与 CLI 封装中的精选工具聚合成 **1 条统一网关入口**（`/mcp/bundle/{code}`），支持工具白名单裁剪、防冲突域前缀、员工视角预览（Preview as User）与热更新；提供 **标准直接暴露** 与 **动态工具发现（仅暴露 2 个元工具，省 65%+ Token、消除客户端超工具上限告警）** 双模式。
- **AI Skill 技能广场与客户端适配**：遵循 `SKILL.md` 目录树规范，支持渐进式披露文件预览、Prompt 注入与脚本 AST 安全扫描、真实安装/收藏统计；内置「接入客户端管理」集中维护 `Cursor`、`WorkBuddy`、`Claude Code`、`Antigravity`、`Dify` 及管理员自定义目标客户端的安装路径与命令模板。
- **企业级 CLI 管理平台**：统一治理企业自研、商业厂商与开源 CLI，支持真实二进制制品包上传与 SHA-256 签名校验、多版本切换/回滚/漏洞强制升级召回及面向本地老版本的 PAT 更新服务；落地 **本地受控启动器 `ih`（零落盘内存态凭据注入 + 高危命令异步 HITL 轮询放行）** 与 **云端隔离沙箱 `CliSandboxExecutor`（`SUBPROCESS` / `DOCKER`，零 `sh -c`、超时强杀、输出脱敏）** 双模运行，支持 4 级子命令护栏及一键转换配套 Skill / MCP。

### 2. 存量系统零代码封装与生态互通
- **存量 API 零代码封装引擎**：支持 OpenAPI 导入、手工录入与网关同步，AES-256-GCM 托管多形态上游认证凭据，零代码生成受控 `API_WRAPPER` MCP 并由网关执行透明 HTTP 代理。
- **Nacos 服务 / OpenAPI 双向同步**：支持配置多套 Nacos 集群与命名空间，正向自动拉取 Spring Cloud / Dubbo 微服务实例与 OpenAPI 文档一键封装为受控 MCP（强制走审批流）；反向可将已审批上架且健康的 MCP / Skill 元数据以标准 `nacos-ai-registry/v1` 格式同步注册至 Nacos AI Registry。
- **官方标准 MCP Registry API**：对外暴露兼容 `mcp-registry/v0.1` 的只读发现接口（`GET /v1/servers` 与 `/v1/servers/{namespace}/{name}`），严格脱敏输出 `healthSummary`，支持可选 Bearer 鉴权、30s 快照缓存并自动隐藏已熔断服务。
- **统一多版本工作台**：MCP、Skill 与 CLI 共享「运行中 / 在研 / 历史归档」多版本演进体系，支持审批后原子切流与一键回滚。

### 3. 零信任安全与 OWASP 运行时防护
- **分层凭证与上架硬锁**：提供企业应用 API Key（`app_live_*`）与个人访问令牌 PAT（`ih_pat_*`），支持 24 小时双活平滑轮换；全栈强锁仅通过审批上架（`PUBLISHED && LISTED`）的资产允许暴露与调用。
- **防 Rug-Pull 契约防篡改熔断**：资产审批上架自动锁定规范化 Tools SHA-256 基线指纹，实时检测多语种 Prompt 注入与契约静默篡改；发现异常立即熔断单 MCP 网关（`403 CONTRACT_DRIFT_BLOCKED`），并对关联 vMCP 岗位能力包执行 **局部隔离**（仅屏蔽异常源工具，其余健康工具不中断），支持逐行 Diff 核查与安全复审。
- **响应 PII 与密钥红线实时脱敏**：全网关响应链路默认开启敏感数据自动掩码（手机号、身份证、银行卡、邮箱与自定义防 ReDoS 正则），内置强制锁定不可关闭的 **密钥红线规则**（`sk-*`、`AKIA*`、`ih_pat_*`、私钥等），配套零副作用安全演练台。
- **出网 SSRF 防火墙与网络治理**：`OutboundUrlGuard` 内置 4 项不可绕过 SSRF 底线（阻断回环、云元数据、高危端口与 3xx 重定向），同步守护 API 代理、Nacos 集群、CLI 制品源、OIDC 发现与 SIEM 外推端点；配套平台域名 HTTPS 证书托管与跨网段网络开通审批流。

### 4. 企业级 IAM、单点登录与 BPMN 2.0 审批编排
- **组织架构与动态 RBAC / SoD**：支持多级组织架构、账号生命周期（激活/离职实时踢出 JWT）与数据库驱动的动态权限菜单（`iam_permission_menu`），全栈打通角色数据范围（`dataScope`）隔离；内置双栏组织树形批量选人器与动态职责分离（SoD）规则校验。
- **企业单点登录（OIDC PKCE）与会话安全**：完整实现 OIDC Authorization Code + PKCE (S256) + JWKS RS256 验签、属性映射与首次登录自动开户；支持强制 SSO + 超管应急通道、PBKDF2-SHA256 密码存储、DB 级多副本失败锁定（HTTP 423）、动态会话时长、在线会话强踢及跨标签页 401 同步回收。
- **可视化 BPMN 2.0 审批与流程中心**：内置 `bpmn-js` 流程设计器与「分类红线 > 机构特例 > 平台全局」两层路由引擎，统一承载 MCP / Skill / CLI / vMCP 发布、版本升级、授权订阅、高危 HITL 与网络开通审批；流程中心支持转办、加签、抄送、委派、4 步网关连通性探测与站内通知。

### 5. 全链路可观测、资产健康度与 SIEM 审计
- **6-Tab 只读防篡改审计中心**：覆盖 MCP 调用日志、CLI 执行与更新审计、管理操作（Before/After JSON Diff）、登录安全与拦截、SIEM 实时外推及全链路 Trace，敏感字段落库前自动脱敏，支持 CSV/JSON 导出。
- **全链路分布式 Trace 瀑布流与风险画像**：自动采集跨 vMCP、MCP 网关、契约校验、SSRF 防护、上游 API/CLI 沙箱与 PII 脱敏的毫秒级 Span，支持从审计日志一键穿透甘特瀑布流抽屉（含网关治理开销占比、耗时瓶颈高亮与直达关联资产），并提供慢调用 P95/P99 Top 排行及部门风险画像。
- **透明三维资产健康度与安全策略拓扑**：对 MCP / Skill / CLI 按安全合规、运行稳定、维护活跃三维 0→100 透明评分（逐条展示 `checks` 与 100% 真实 DB 7 日调用趋势，护栏拦截不误扣稳定分），MCP 详情页同步提供 4 段式安全策略与流量链路可视化拓扑。
- **SIEM 实时日志外推**：支持 `WEBHOOK_JSON`、`SPLUNK_HEC`、`OTLP_HTTP`、`SYSLOG_HTTP` 4 种协议，鉴权 Token AES-256 加密存储，内置有界异步队列、指数退避重试与连通性诊断。

### 6. 双引擎 AI 实验场、多语言与极简交付
- **AI 双引擎实验场**：同步挂载多个 Skill 与 Remote MCP（含 API / CLI 封装服务），对接多供应商大模型（API Key AES-256 密文存储），高危工具触发人工二次确认（HITL）。
- **全栈 6 国语言 & 企业级交互**：支持简体中文、English、Русский、日本語、한국어、Deutsch 自动探测与前后端同步本地化；全站表格统一分页、列锁定与列宽拖拽记忆；内置自动化单元测试、端到端回归测试与多语言门禁。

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

### Docker Compose 一键部署（推荐）
```bash
git clone https://github.com/yuyang-lion/IntelliHub.git
cd IntelliHub
cp .env.example .env   # 请修改数据库密码、随机安全密钥与 APP_INIT_PASSWORD（生产建议设 APP_INIT_MUST_CHANGE_PASSWORD=true）
docker compose up -d --build
# 访问 http://127.0.0.1:8080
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

## 开源协议（License）

本项目采用 **[GNU Affero General Public License v3.0（AGPLv3）](./LICENSE)** 开源协议发布。
