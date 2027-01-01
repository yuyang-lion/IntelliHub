<div align="center">

<img src="./docs/assets/logo.svg" width="88" height="88" alt="IntelliHub Logo" />

# IntelliHub · 智枢

**Enterprise MCP, Skill & CLI Governance Platform**

[简体中文](./README.md) | **English** | [Русский](./README.ru.md) | [日本語](./README.ja.md) | [한국어](./README.ko.md) | [Deutsch](./README.de.md)

[Website](https://yuyang-lion.github.io/IntelliHub/) · [Interactive Architecture](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [User Manual](./docs/intellihub_user_manual.md)

[![CI](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml/badge.svg)](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml)
[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](./LICENSE)
[![Vue 3](https://img.shields.io/badge/Frontend-Vue_3_+_Vite_6-42b883.svg)](./frontend-vue)
[![Spring Boot 3](https://img.shields.io/badge/Backend-Spring_Boot_3_+_Java_17-6db33f.svg)](./backend-java)
[![MySQL 8.0](https://img.shields.io/badge/Database-MySQL_8.0-4479a1.svg)](./backend-java/src/main/resources/sql/schema.sql)
[![Docker](https://img.shields.io/badge/Deploy-Docker_Compose-2496ed.svg)](./docker-compose.yml)

</div>

---

**IntelliHub (智枢)** is an enterprise-grade unified governance, zero-trust gateway, **distributed Trace waterfall observability**, **Nacos Service / OpenAPI bidirectional sync**, **OWASP MCP runtime content guard**, **SIEM real-time observability**, SSRF egress firewall, and distribution platform for **MCP (Model Context Protocol)** tools, **Virtual Aggregated MCPs (vMCP)**, **AI Skills (`SKILL.md`)**, and **Enterprise CLIs**. Built with Vue 3, Spring Boot 3, MyBatis-Plus, MySQL 8.0 (**47 tables**), and `bpmn-js`, it ships as a single-port (`8080`) production architecture out of the box.

## Key Capabilities (v4.8)

- **Distributed Full-Chain Trace Waterfall & Risk/Latency Analytics (New in v4.8)**: Completes end-to-end observability across every AI tool execution (MySQL table `#47 trace_span`). ① **Automatic Span Capture & Pre-Write Secret Redaction**: Instruments vMCP dispatch, MCP gateway auth, Anti-Rug-Pull contract verification, SSRF guard, upstream API proxy, CLI cloud sandbox, and PII/Secret redaction with millisecond spans; scrubs `Bearer`, `ih_pat_*`, `sk-*`, `AKIA*`, and PII before DB write. ② **Audit Center Tab 6 Waterfall & 1-Click Drill-Down**: Features inline color-coded stage micro-bars, 1-click drill-down from any `TraceID` into a Gantt waterfall modal with bottleneck detection, sanitized input/output inspector, and direct jump to linked assets. ③ **Latency & Security Risk Analytics**: Aggregates governance P99 overhead, Top slowest tools (P95/P99), high-frequency PII/Redline/SSRF/Rug-Pull risk services, and per-department breakdown (enforcing `dataScope` isolation).

- **Nacos Service / OpenAPI Bidirectional Sync (New in v4.7)**: Natively integrated into the Zero-Code API-to-MCP Engine to bridge enterprise microservice registries with AI capability governance. ① **Secure Cluster Management**: Manage multiple Nacos clusters, namespaces, groups, and `NONE` / `USER_PASS` / `ACCESS_TOKEN` auth (AES-256-GCM encrypted at rest, never leaked) with mandatory `OutboundUrlGuard` SSRF enforcement. ② **Forward Pull → Controlled MCP**: Automatically pull Spring Cloud / Dubbo microservice instances and OpenAPI docs, classify method risk levels, and 1-click wrap into `NACOS_SYNC` data sources, `legacy_api` mappings, and `API_WRAPPER` MCPs routed through BPMN 2.0 `PUBLISH_VERIFY` approval (`MNC*`). ③ **Reverse Sync → Nacos AI Registry**: Strictly allows only `PUBLISHED & LISTED` and non-circuit-broken MCPs / Skills, providing live `nacos-ai-registry/v1` JSON preview and single/batch push to `/nacos/v1/cs/configs` with full audit trails.

- **SIEM Real-Time Export + Transparent 3D Asset Health + Official MCP Registry API (v4.6 / v4.6.1 Hardened)**: Closes the enterprise observability, security, and ecosystem loop. ① **Production SIEM Streaming (Audit Tab 5)**: Streams over `WEBHOOK_JSON`, `SPLUNK_HEC`, `OTLP_HTTP`, and `SYSLOG_HTTP` with AES-256 tokens, `OutboundUrlGuard` SSRF checks, **30s sink cache, 256-slot bounded async queue, exponential backoff retry, and optional `MCP_CALL` streaming**. ② **Batched 0→100 3D Health & Single-MCP Security Policy Topology**: Uses **single-SQL 7-day `GROUP BY` + 30s cache** (zero N+1) to expose itemized `checks` & 100% real 7d trends across MCP/Skill/CLI checkup cards, plus a **4-stage visual Security Policy Topology** on every MCP detail page. ③ **Hardened MCP Registry API (`/v1/servers`)**: Strictly sanitized `healthSummary` (zero internal `orgName` or employee names), optional `APP_REGISTRY_REQUIRE_AUTH=true` Bearer auth, 30s snapshot cache, and **real member-aggregated vMCP bundle scoring**. ④ **Local `ih` Async `HIGH_RISK` HITL Loop**: Suspends high-risk local CLI calls into Process Center (`CLI_HITL`), polls every 2s, and issues a one-time 60s zero-disk credential ticket (`409` anti-replay).

- **OWASP MCP Runtime Content & Contract Protection (New in v4.5)**: Completes the zero-trust triad (Admission BPMN + Egress SSRF + Runtime Guard) aligned with OWASP MCP Top 10 (`MCP-01` Tool Poisoning / Rug-Pull & `MCP-05` Sensitive Data Leakage). ① **Anti-Rug-Pull Circuit Breaker & vMCP Local Isolation**: Locks deterministic SHA-256 tool-contract baselines upon approval and scans for multi-language prompt injection / exfiltration signatures; compromised MCPs are immediately circuit-broken (`403 CONTRACT_DRIFT_BLOCKED`) while linked vMCP Role Bundles apply **local per-MCP isolation** (hiding only the poisoned source's tools so healthy tools keep running), backed by side-by-side Diff inspection, refusal of direct trust on poisoned contracts, and BPMN 2.0 re-approval. ② **Real-Time Response PII & Secret Redaction Middleware**: Masks sensitive fields (mobile, ID card, bank card, email) and enforces a **locked Secret Redline** (`sk-*`, `AKIA*`, `ih_pat_*`, PEM keys — non-disableable even in Observe mode) plus ReDoS-safe custom regex rules and a zero-side-effect **Live Guard Simulator**.

- **Virtual Aggregated MCP (vMCP / Role Bundles) & Dynamic Tool Discovery (New in v4.4)**: Bundle curated tools from Native MCPs, API-to-MCP proxies, and CLI wrappers into **1 unified Streamable HTTP endpoint** (`/mcp/bundle/{bundleCode}`) per role with conflict-safe domain prefixes and zero-touch hot reload. Toggle between **Direct Exposure** and **Dynamic Tool Search** (exposing only 2 meta-tools — `intellihub_search_tools` with live domain capability summary + `intellihub_call_tool` — eliminating 80-tool client warnings & cutting token usage by 65%+). Includes **Preview as User** + visual policy topology, 1-config employee onboarding, duplicate-mount hints on MCP detail pages, and conditional BPMN 2.0 approval (`WF_GLOBAL_BUNDLE_PUBLISH`).

- **Enterprise CLI Management Platform (New in v4.3)**: Govern **Internal + Commercial Vendor + Open Source** CLIs with a **4-state dynamic creation form** (`Source Origin × Distribution × Execution Mode` + real binary artifact upload & SHA-256 verification), **mandatory BPMN 2.0 release approval** (`WF_GLOBAL_CLI_PUBLISH`), unified multi-version atomic switch/rollback/recall, and a **Platform CLI Update Service** (local old CLIs authenticate via `Bearer ih_pat_*` to check/download SHA-256 verified updates on macOS/Linux Bash 3.2+). Combines **local `ih` zero-disk credential injection** + **pluggable real cloud sandbox `CliSandboxExecutor` (`AUTO | SUBPROCESS | DOCKER`, no `sh -c`, timeout kill, stdout secret redaction)**, 4-level subcommand guardrails, **1-click CLI → Skill** and **CLI → MCP (`CLI_WRAPPER` real gateway/inspector/playground bridge)**, plus `OutboundUrlGuard` egress validation and dedicated CLI audit trails.
- **Customizable Target Client Management (New in v4.3)**: Manage built-in (`Cursor`, `WorkBuddy`, `Claude Code`, `Antigravity`, `Dify`) and custom AI IDEs / desktop agents with global/project install paths and CLI templates synced live to Skill Plaza & CLI Detail; includes full Streamable HTTP `capabilities` handshake compatibility for WorkBuddy and modern MCP clients.
- **Zero-Trust MCP Gateway & Layered Credentials**: Streamable HTTP / SSE & JSON-RPC 2.0 with enterprise App API Keys (`app_live_*`), Personal Access Tokens (`ih_pat_*`), **24h dual-active key rotation**, and strict `PUBLISHED && LISTED` enforcement.
- **Enterprise OIDC PKCE SSO & Hardened Production Auth**: Standards-compliant **OIDC Authorization Code + PKCE (S256) + JWKS RS256** with `attrMapping` & `ssoAutoProvision`; production mode (`APP_DEMO_MODE=false`) blocks simulated logins, protects built-in super-admin, enforces **DB-backed lockout (HTTP 423)**, dynamic `sessionTtlHours`, PBKDF2 migration, and cross-tab 401 sync.
- **Network & Outbound Egress Security (SSRF) + Zero-Code API-to-MCP**: Built-in `OutboundUrlGuard` with 4 non-bypassable SSRF baselines guarding both API proxy upstreams and CLI external download/mirror URLs; unified `asset_version` workbench across MCPs, Skills & CLIs.
- **Dynamic RBAC, 6-Tab Audit & 6-Language Gate**: DB-driven permission menus (`iam_permission_menu`) enforced across router, filter & `dataScope`; unified pagination + column pinning/resizing across all tables; 6-Tab append-only audit center (MCP / CLI / Admin Diff / Security / SIEM Export / Distributed Trace Waterfall); backed by **93 JUnit 5 unit tests + 24 E2E suites + 6-language gate (`111×6` + `682×5` UI dictionary)**.

## Full-Stack System Architecture

> 💡 **Live Interactive Architecture**: Explore **36 real source nodes**, instant keyword filtering, and **12 animated core business flows** → **[Open Interactive Diagram](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html)**

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/architecture.svg" alt="IntelliHub v4.8 Full-Stack Architecture" width="100%" />
  </a>
</p>

## Documentation & Interactive Assets (v4.8)

| Asset | Description | Link |
| :--- | :--- | :--- |
| **Official Website (6 Languages)** | GitHub Pages product homepage | <https://yuyang-lion.github.io/IntelliHub/> |
| **Interactive Architecture** | 36 clickable nodes + 12 animated flows (47 MySQL tables) | [Live Demo](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [SVG](./docs/assets/architecture.svg) |
| **Product User Manual** | Portal/Console guides, CLI Platform, OIDC PKCE SSO & troubleshooting | [docs/intellihub_user_manual.md](./docs/intellihub_user_manual.md) |

## Quick Start

### Docker Compose (Recommended)
```bash
git clone https://github.com/yuyang-lion/IntelliHub.git
cd IntelliHub
cp .env.example .env   # Edit DB password, random secrets, and APP_INIT_PASSWORD (set APP_INIT_MUST_CHANGE_PASSWORD=true in prod)
docker compose up -d --build
# Visit http://127.0.0.1:8080
```

### Local Single-Port Build
```bash
cp .env.example .env
./scripts/build-and-start.sh
# Visit http://127.0.0.1:8080
```

## MCP Streamable HTTP Gateway Example
```bash
curl -X POST http://127.0.0.1:8080/mcp/v1/M0060100021 \
  -H "Authorization: Bearer mcp_live_7e3a91c4b2f08d61a9e2c118" \
  -H "Content-Type: application/json" \
  -d '{"jsonrpc":"2.0","id":1,"method":"tools/list"}'
```

## License

This project is licensed under the **[GNU Affero General Public License v3.0 (AGPLv3)](./LICENSE)**.
