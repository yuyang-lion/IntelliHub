<div align="center">

<img src="./docs/assets/logo.svg" width="88" height="88" alt="IntelliHub 智枢 Logo" />

# IntelliHub · 智枢

**企业级 MCP、AI Skill 与 CLI 统一管理平台（Enterprise MCP, Skill & CLI Governance Platform）**

**简体中文** | [English](./README.en.md) | [Русский](./README.ru.md) | [日本語](./README.ja.md) | [한국어](./README.ko.md) | [Deutsch](./README.de.md)

[官方网站](https://yuyang-lion.github.io/IntelliHub/) · [动态交互架构图](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [产品使用手册](./docs/intellihub_user_manual.md)

[![CI](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml/badge.svg)](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml)
[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](./LICENSE)
[![Vue 3](https://img.shields.io/badge/Frontend-Vue_3_+_Vite_6-42b883.svg)](./frontend-vue)
[![Spring Boot 3](https://img.shields.io/badge/Backend-Spring_Boot_3_+_Java_17-6db33f.svg)](./backend-java)
[![MySQL 8.0](https://img.shields.io/badge/Database-MySQL_8.0-4479a1.svg)](./backend-java/src/main/resources/sql/schema.sql)
[![Docker](https://img.shields.io/badge/Deploy-Docker_Compose-2496ed.svg)](./docker-compose.yml)

</div>

---

**智枢（IntelliHub）**是面向企业的 **MCP（Model Context Protocol）+ 虚拟聚合 MCP（vMCP）+ AI Skill + 企业级 CLI** 统一注册、零信任网关鉴权、**全链路调用追踪 Trace 瀑布流**、**Nacos 服务 / OpenAPI 双向同步**、**OWASP MCP 运行时内容防护**、**SIEM 实时外推与透明三维健康度治理**、出网 SSRF 安全防护、BPMN 2.0 审批编排与双引擎调试平台（Vue 3 + Spring Boot 3 + MyBatis-Plus + MySQL 8.0 **47 表** + bpmn-js），采用单端口（`8080`）与 6 国语言自动探测架构，开箱即用。

## 核心亮点（v4.8）

- **全链路调用追踪 Trace 瀑布流与风险/耗时画像（v4.8 重磅新增）**：补齐企业级可观测与安全溯源最后一块拼图（表 `#47 trace_span`）。① **全链路自动埋点与强制脱敏**：在 vMCP 能力包分发、MCP 网关鉴权、防 Rug-Pull 契约校验、SSRF 出网护栏、上游 API 代理、CLI 云端沙箱与响应 PII/密钥脱敏全路径自动采集毫秒级 Span，写盘前强制抹除 `Bearer`/`ih_pat_*`/`sk-*`/`AKIA*` 及敏感 PII（明文永不落盘）；② **审计中心 6-Tab 瀑布流与一键穿透**：新增「全链路 Trace 瀑布流」Tab，列表内置彩色阶段耗时微图，支持从 MCP 调用日志点击 `Trace ID` 一键穿透打开甘特瀑布流弹窗，逐节点查看脱敏入参/出参、耗时瓶颈、安全命中证据与直达关联资产整改；③ **性能瓶颈与安全风险画像**：实时聚合网关纯治理 P99 延迟、慢调用工具 P95/P99 Top 排行、高频 PII/红线/SSRF/熔断风险服务与部门风险分布。

- **Nacos 服务 / OpenAPI 双向同步（v4.7 重磅新增）**：原生深度集成于「存量 API 零代码封装引擎」，打通企业存量微服务注册中心与 AI 能力治理闭环。① **集群纳管与安全底线**：支持配置多套 Nacos 集群地址、命名空间、分组及 `NONE` / `USER_PASS` / `ACCESS_TOKEN` 鉴权（凭据 AES-256-GCM 密文落库永不回显），所有 Nacos 端点强制经 `OutboundUrlGuard` 拦截 SSRF；② **正向拉取与一键封装受控 MCP**：自动拉取存量 Spring Cloud / Dubbo 微服务实例与 OpenAPI 文档，解析接口方法与风险等级，一键生成 `NACOS_SYNC` 数据源、`legacy_api` 映射、`API_WRAPPER` 受控 MCP 并强制进入 BPMN 2.0 发布审批（`MNC*`）；③ **反向同步至 Nacos AI Registry**：仅放行已审批上架（`PUBLISHED & LISTED`）且未触发防 Rug-Pull 熔断的 MCP / Skill，支持标准 `nacos-ai-registry/v1` JSON 在线预览与单条/批量推送至 `/nacos/v1/cs/configs`，全程留痕审计。

- **SIEM 实时日志外推 + 透明三维资产健康度 + 标准 MCP Registry API（v4.6 / v4.6.1 持续加固）**：补齐企业级可观测与生态互通闭环。① **SIEM 实时外推（审计中心 5-Tab）**：支持 `WEBHOOK_JSON`、`SPLUNK_HEC`、`OTLP_HTTP`、`SYSLOG_HTTP` 4 种协议，鉴权 Token 经 AES-256-GCM 加密、强制 `OutboundUrlGuard` SSRF 校验，内置 **30s 通道缓存 + 256 槽有界异步队列 + 5xx 指数退避重试 + 可选 `MCP_CALL` 高频流水桥接**；② **0→100 透明三维资产健康度 + 单 MCP 安全策略拓扑**：采用 **单次 SQL 7 日批量聚合 + 30s 缓存**（零 N+1）公开 `checks` 明细与 100% 真实 7 日趋势（护栏拦截不误伤稳定性），三端详情页内置可展开体检报告卡，MCP 详情页同步提供 **4 段式安全策略与流量链路可视化拓扑**；③ **官方标准 MCP Registry API**：原生暴露 `GET /v1/servers` 与 `/v1/servers/{namespace}/{name}`（严格脱敏仅公开 `healthSummary`，支持 `APP_REGISTRY_REQUIRE_AUTH=true` 鉴权与 30s 快照缓存，vMCP 能力包按成员实时聚合评分并自动隐藏熔断服务）；④ **本地 `ih` 高危命令异步 HITL 闭环**：本机 `ih run` 触发 `HIGH_RISK` 自动挂起生成流程中心 `CLI_HITL` 确认单，终端每 2s 轮询等待审核员放行后一次性签发 60s 零落盘凭据（二次重放返回 `409`）。

- **OWASP MCP 运行时内容与契约防护（v4.5 重磅新增）**：补齐“准入审批 + 出网防火墙 + 运行时内容护栏”最后一块零信任拼图（对标 OWASP MCP Top 10 `MCP-01` 工具投毒 / `MCP-05` 敏感数据外泄）。① **防 Rug-Pull 契约静默篡改熔断**：审批上架自动锁定规范化 Tools SHA-256 指纹基线，实时扫描 `<IMPORTANT>` / `ignore previous instructions` / `exfiltrate` / 凭据外传等多语种 Prompt 注入投毒；命中异常立即熔断单 MCP 网关（`403 CONTRACT_DRIFT_BLOCKED`），并对关联岗位能力包（vMCP）执行 **局部隔离**（仅屏蔽异常 MCP 工具，包内其余正常工具照常可用），配套逐行 Diff 对比、禁止绕过审批直接信任与 BPMN 2.0 安全复审；② **响应体 PII 与密钥实时脱敏中间件**：全网关返回链路默认开启自动掩码脱敏，内置 5 大开箱规则（平台密钥/云 AK/私钥红线强制锁定不可关闭 + 手机号/身份证/银行卡/邮箱）及防 ReDoS 自定义正则，配套零副作用「实时安全检测与脱敏演练台」。

- **虚拟聚合 MCP（岗位能力包 / vMCP）与动态工具发现（v4.4 重磅新增）**：将分散在原生 MCP、存量 API 代理与 CLI 封装中的精选工具按岗位/角色打包为 **1 条统一网关入口**（`/mcp/bundle/{bundleCode}`），支持跨服务工具裁剪、防冲突域前缀与全员热更新；独创 **「标准直接暴露 vs ⚡动态工具发现（Tool Search）」**双模式（动态模式仅向 WorkBuddy / Cursor 暴露 `intellihub_search_tools` + `intellihub_call_tool` **2 个极简元工具**并附聚合域摘要，根治超 80 工具告警、省 65%+ Token）；管控台内置 **「按员工视角预览（Preview as User）」+ 安全策略可视化拓扑**，门户提供员工 1 条配置极简接入与 MCP 详情页防重复挂载提醒，含写/高危工具包强制走 BPMN 2.0 审批（`WF_GLOBAL_BUNDLE_PUBLISH`）。

- **企业级 CLI 管理平台（v4.3 重磅新增）**：统一纳管 **企业自研 + 商业厂商 + 外部开源** 混合来源 CLI；支持 **「+ 新建 CLI」4 态动态联动表单**（来源类型 × 分发方式 × 执行模式联动 + 真实二进制制品包上传与 SHA-256 校验）、**强制 BPMN 2.0 审批后方可使用**（`WF_GLOBAL_CLI_PUBLISH`）、统一多版本切流/回滚/漏洞召回与 **平台更新服务**（本地老版本经 `Bearer ih_pat_*` 一键检测更新与 SHA-256 签名下载，兼容 macOS/Linux Bash 3.2+ 与含空格路径）；落地 **本地受控启动器 `ih` 零落盘凭据注入 + 可插拔真实云端沙箱 `CliSandboxExecutor`（`AUTO | SUBPROCESS | DOCKER`，零 `sh -c`、超时强杀、输出脱敏 `******`）** 双模执行、4 级子命令护栏，并支持 **CLI 一键生成配套 Skill** 与 **CLI 一键封装 MCP（`CLI_WRAPPER` 真实网关/实验场/调测桥接）**；所有外部下载/私服源强制接入 `OutboundUrlGuard` 外联白名单拦截，全链路写入「监控与全链路审计 · CLI 审计」Tab。
- **可自定义「接入客户端管理」（v4.3 新增）**：统一维护 `Cursor`、`WorkBuddy`、`Claude Code`、`Antigravity`、`Dify` 及管理员自定义目标客户端，配置全局/项目安装目录与命令模板并实时联动 Skill 广场与 CLI 详情页一键接入；同步优化 MCP Streamable HTTP 协议 `capabilities` 握手兼容性。
- **零信任 MCP 网关 & 分层凭证体系**：原生支持 Streamable HTTP / SSE 与 JSON-RPC 2.0，提供企业应用 API Key（`app_live_*`）+ 个人访问令牌 PAT（`ih_pat_*`）双活策略、24h 密钥平滑轮换，全栈强锁仅 `PUBLISHED && LISTED` 资产可曝光与调用。
- **企业级 OIDC PKCE 单点登录 & 生产鉴权加固**：完整实现标准 **OIDC Authorization Code + PKCE (S256) + JWKS RS256 验签**、属性映射（`attrMapping`）与首次登录自动开户（`ssoAutoProvision`）；生产模式（`APP_DEMO_MODE=false`）默认阻断模拟登录，落地 **内置超管防误删保护**、**DB 级多副本共享失败锁定（HTTP 423）**、动态会话时长、PBKDF2 密码迁移与多标签页 401 同步回收。
- **网络与外联安全（SSRF 防护） & 存量 API 零代码封装**：内置 `OutboundUrlGuard` 4 项不可绕过 SSRF 安全底线，同步守护 **存量 API 封装代理** 与 **CLI 外部下载/私服源**；支持「默认安全 / 仅限名单内地址」「直接拦截 / 灰度试跑」、平台域名证书管理及 BPMN 审批网络开通申请单；MCP、Skill 与 CLI 共享统一多版本工作台。
- **动态 RBAC 权限、全站表格交互 & 6 语言门禁**：数据库驱动动态菜单树（`iam_permission_menu`）并全栈打通 `dataScope` 隔离；全站列表统一分页、列锁定与列宽拖拽；6-Tab 防篡改审计中心（MCP / CLI / 管理操作 Before-After Diff / 安全拦截 / SIEM 实时外推 / 全链路 Trace 瀑布流）；CI 覆盖 **93 项 JUnit 5 单元测试**、**24 套件全链路 E2E** 与全栈 6 语言门禁（`111×6` + `682×5` 全量词典）。

## 全栈系统架构图

> 💡 **在线动态交互架构图**：支持点击 **36 个真实源码节点**查看路由/表结构、实时关键词筛选，并支持 **12 条核心链路动画演示** → **[打开动态架构图](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html)**

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/architecture.svg" alt="IntelliHub 智枢 v4.8 全栈系统架构图" width="100%" />
  </a>
</p>

## 核心文档与交互资产（v4.8）

| 文档 / 资产 | 说明 | 入口 |
| :--- | :--- | :--- |
| **官方网站（6 国语言）** | GitHub Pages 托管产品官网 | <https://yuyang-lion.github.io/IntelliHub/> |
| **动态交互架构图** | 36 节点源码/表结构探查 + 12 条核心链路单步动画（47 张 MySQL 表） | [在线体验](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [矢量图](./docs/assets/architecture.svg) |
| **产品使用手册** | 门户/管控全功能操作、CLI 管理平台、OIDC PKCE 接入与运维排障 | [docs/intellihub_user_manual.md](./docs/intellihub_user_manual.md) |

## 快速启动

### Docker Compose 一键部署
```bash
git clone https://github.com/yuyang-lion/IntelliHub.git
cd IntelliHub
cp .env.example .env   # 请修改数据库密码、安全密钥与 APP_INIT_PASSWORD（生产建议设 APP_INIT_MUST_CHANGE_PASSWORD=true）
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
  -H "Authorization: Bearer mcp_live_7e3a91c4b2f08d61a9e2c118" \
  -H "Content-Type: application/json" \
  -d '{"jsonrpc":"2.0","id":1,"method":"tools/list"}'
```

## 开源协议（License）

本项目采用 **[GNU Affero General Public License v3.0（AGPLv3）](./LICENSE)** 开源协议发布。
