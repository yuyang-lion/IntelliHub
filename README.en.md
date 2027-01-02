<div align="center">

<img src="./docs/assets/logo.svg" width="88" height="88" alt="IntelliHub Logo" />

# IntelliHub · 智枢

**Enterprise MCP, AI Skill & CLI Governance Platform**

[简体中文](./README.md) | **English** | [Русский](./README.ru.md) | [日本語](./README.ja.md) | [한국어](./README.ko.md) | [Deutsch](./README.de.md)

[Website](https://yuyang-lion.github.io/IntelliHub/) · [Interactive Architecture](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [User Manual](./docs/intellihub_user_manual.md) · [Releases](https://github.com/yuyang-lion/IntelliHub/releases)

[![CI](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml/badge.svg)](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/yuyang-lion/IntelliHub?color=2563eb)](https://github.com/yuyang-lion/IntelliHub/releases)
[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](./LICENSE)
[![Vue 3](https://img.shields.io/badge/Frontend-Vue_3_+_Vite_6-42b883.svg)](./frontend-vue)
[![Spring Boot 3](https://img.shields.io/badge/Backend-Spring_Boot_3_+_Java_17-6db33f.svg)](./backend-java)
[![MySQL 8.0](https://img.shields.io/badge/Database-MySQL_8.0-4479a1.svg)](./backend-java/src/main/resources/sql/schema.sql)
[![Docker](https://img.shields.io/badge/Deploy-Docker_Compose-2496ed.svg)](./docker-compose.yml)

</div>

---

**IntelliHub (智枢)** is a production-ready **enterprise AI capability governance and zero-trust gateway platform**. It unifies **MCP (Model Context Protocol) servers, Virtual Aggregated MCPs (Role Bundles / vMCP), AI Skills (`SKILL.md`), and Enterprise CLIs** into a single lifecycle covering registration, approval, zero-trust invocation, runtime content defense, and full-chain observability.

Built with **Vue 3, Spring Boot 3, Java 17, MyBatis-Plus, MySQL 8.0, and `bpmn-js`**, it ships as a **single-port (`8080`)** deployment with automatic 6-language detection out of the box.

> 📌 For version-by-version release notes and changelogs, see **[GitHub Releases](https://github.com/yuyang-lion/IntelliHub/releases)**.

---

## Platform Capabilities

### 1. Four-Domain LIVE Evaluation, Unified Workbench & AI Marketplaces
- **Four-Domain Online Evaluation Suite & LIVE Execution (`/console/c16` · New in v5.2)**: Dedicated evaluation modes for MCP, Skill, CLI, and vMCP with searchable platform asset binding and 1-click eval jump from all 4 asset management tables; supports **JSON / JSONL / CSV / YAML** dataset uploads (pre-write secret/PII redaction), 4-domain templates, suite JSON export, in-page Trace-to-Case import, and isolated read-only Fixture attachments; toggles between **Safe Dry-Run (`DRY_RUN`)** and **Real Plugin Execution (`LIVE`)** (MCP JSON-RPC `tools/list`+`tools/call` behind SSRF guard, Skill `SKILL.md`+LLM With-vs-No-Skill comparison, CLI `CliSandboxExecutor` + command policy, vMCP real token-savings measurement & Fail-Closed—automatically downgrading high-risk writes to zero-side-effect `DRY_RUN_BLOCKED`), with Dual-Version Diff, Matrix View, Evidence-Backed Judge, and BPMN release approval gates.
- **Unified Employee Workbench (`/portal/workbench` · v5.1)**: Default landing page after login with the complete 8-item portal navigation, centered greeting & `⌘K` global command search (live asset/order suggestions plus `?q=` / `?mcp=` / `?skill=` handoff to AI Playground), left-side profile/PAT/7-day call trend sidebar with preferences drawer, SoD-001 pending approval cards with **in-place approval detail modal** (`ApprovalOrderDetailModal`), 4-tab authorized capabilities, and role-based recommendations.
- **MCP Plaza & Standard Gateway**: Govern Remote (Streamable HTTP / SSE) and Local (STDIO) MCP servers over JSON-RPC 2.0 with an interactive Tool Inspector, self-service trials, formal authorization workflows, and 1-click IDE config snippets.
- **Virtual Aggregated MCP (Role Bundles / vMCP)**: Bundle curated tools from Native MCPs, API-to-MCP proxies, and CLI wrappers into **one unified endpoint** (`/mcp/bundle/{code}`) per role with conflict-safe domain prefixes, Preview as User, and zero-touch hot reload. Toggle between **Direct Exposure** and **Dynamic Tool Search** (exposing only 2 meta-tools, cutting context token usage by 65%+ and eliminating 80-tool client warnings).
- **AI Skill Plaza & Target Client Manager**: Standard `SKILL.md` progressive-disclosure file tree, prompt-injection & script AST scanning, real DB install/star metrics, and customizable target client templates (`Cursor`, `WorkBuddy`, `Claude Code`, `Antigravity`, `Dify`, or custom IDEs).
- **Enterprise CLI Management Platform**: Govern internal, commercial vendor, and open-source CLIs with binary artifact upload & SHA-256 verification, version switching/rollback/recall, and a PAT-authenticated self-update service. Supports dual-mode execution—local `ih` zero-disk credential injection with async `HIGH_RISK` HITL polling + pluggable cloud sandbox `CliSandboxExecutor` (`SUBPROCESS` / `DOCKER`, zero `sh -c`, timeout kill, output masking)—plus 4-level subcommand guardrails and 1-click CLI → Skill / MCP wrapping.

### 2. Zero-Code Legacy Integration & Ecosystem Interop
- **Zero-Code API-to-MCP Engine**: Import OpenAPI specs, register manual endpoints, or sync gateways with AES-256-GCM encrypted upstream credentials to expose legacy REST APIs as governed `API_WRAPPER` MCPs.
- **Nacos Service / OpenAPI Bidirectional Sync**: Connect multiple Nacos clusters and namespaces to pull Spring Cloud / Dubbo microservices and OpenAPI docs into BPMN-approved MCPs, and optionally reverse-push approved, healthy MCPs and Skills to Nacos AI Registry (`nacos-ai-registry/v1`).
- **Official MCP Registry API**: Expose a read-only `mcp-registry/v0.1`-compatible discovery API (`GET /v1/servers` & `/v1/servers/{namespace}/{name}`) with sanitized `healthSummary`, optional Bearer auth, 30s snapshot caching, and automatic hiding of circuit-broken servers.
- **Unified Multi-Version Workbench**: Manage active, draft, and archived versions across MCPs, Skills, and CLIs with atomic switch on approval and 1-click rollback.

### 3. Zero-Trust Security & OWASP Runtime Defense
- **Layered Credentials & Hard Publishing Lock**: Enterprise App API Keys (`app_live_*`) and Personal Access Tokens (`ih_pat_*`) with 24h dual-active rotation; strict `PUBLISHED && LISTED` enforcement across all portals and gateways.
- **Anti-Rug-Pull Contract Circuit Breaker**: Locks deterministic SHA-256 tool-contract baselines upon approval and detects multi-language prompt-injection or silent tool tampering; immediately circuit-breaks compromised MCPs (`403 CONTRACT_DRIFT_BLOCKED`) while applying **local per-MCP isolation** inside vMCP bundles so healthy tools continue running uninterrupted.
- **Real-Time Response PII & Secret Redaction**: Masks sensitive PII (mobile, ID card, bank card, email, and ReDoS-safe custom regex) and enforces a **locked Secret Redline** (`sk-*`, `AKIA*`, `ih_pat_*`, PEM keys) across all gateway responses, paired with a zero-side-effect Live Guard Simulator.
- **Outbound SSRF Firewall & Network Governance**: `OutboundUrlGuard` enforces 4 non-bypassable SSRF baselines (blocking loopback, cloud metadata, high-risk ports, and 3xx redirects) across API proxies, Nacos registries, CLI artifact mirrors, OIDC discovery, and SIEM sinks, alongside HTTPS certificate management and network access approval orders.

### 4. Enterprise IAM, SSO & BPMN 2.0 Workflow Orchestration
- **Organization Directory & Dynamic RBAC / SoD**: Multi-level organization tree, account lifecycle (instant JWT revocation on offboarding), DB-driven permission menus (`iam_permission_menu`), runtime `dataScope` isolation, dual-pane org-tree member picker, and configurable Separation of Duties (SoD) rules.
- **OIDC PKCE SSO & Hardened Session Control**: Standards-compliant OIDC Authorization Code + PKCE (S256) + JWKS RS256 verification, attribute mapping, and JIT auto-provisioning; supports enforce-SSO with emergency admin channel, PBKDF2-SHA256 passwords, DB-backed lockout (HTTP 423), dynamic session TTL, force-kick, and cross-tab 401 sync.
- **Visual BPMN 2.0 Designer & Unified Process Center**: Embedded `bpmn-js` workflow designer with 2-layer routing (`Category > Org > Global`) governing MCP, Skill, CLI, vMCP, subscription, HITL, and network approvals; supports transfer, delegation, CC, 4-step gateway probe, and in-app notifications.
- **Channel Connectors & 6-Language Mobile Approval H5**: Minimal standalone Channel Connectors hub supporting on-demand install, multi-instance & custom channels across Feishu/Lark, Slack, DingTalk, WeCom, Microsoft Teams, Google Chat, and Webhook (dual Enterprise App `App ID / App Secret` & Webhook modes with AES-256-GCM encryption and real HTTP connectivity verification); BPMN nodes select enabled connectors to dispatch native cards linking to the 6-language Mobile Approval H5 (`/m/approve/:orderNo`) with SoD lock & 60s HITL countdown.

### 5. Full-Chain Observability, Health Ratings & SIEM Audit
- **6-Tab Append-Only Audit Center**: Covers MCP calls, CLI executions & updates, Admin Before/After JSON Diff, Security & Login alerts, SIEM streaming, and Distributed Traces with recursive secret masking and CSV/JSON export.
- **Distributed Trace Waterfalls & Risk/Latency Profiles**: Automatically captures millisecond spans across vMCP, MCP gateway, contract guard, SSRF firewall, API/CLI upstream, and PII redaction with pre-write secret scrubbing; provides 1-click Gantt waterfall drill-down, bottleneck detection, P95/P99 slow-tool rankings, and department risk breakdowns.
- **Transparent 3D Asset Health & Policy Topology**: Itemized 0→100 scoring across Security, Stability, and Maintenance with 100% real 7-day DB trends (guardrail blocks never penalize stability) and a 4-stage visual Security Policy Topology on every MCP detail page.
- **Real-Time SIEM Export**: Streams audit events over `WEBHOOK_JSON`, `SPLUNK_HEC`, `OTLP_HTTP`, and `SYSLOG_HTTP` with AES-256 encrypted tokens, bounded async queues, exponential backoff retry, and connectivity diagnostics.

### 6. Dual-Engine AI Playground, Multi-Replica HA & K8s Delivery
- **AI Playground**: Mount multiple Skills and Remote MCPs simultaneously against encrypted multi-provider LLMs with mandatory HITL confirmation for high-risk tools.
- **Distributed Multi-Replica HA & K8s Production Delivery**: Ships with a zero-dependency JDK RESP2 Redis client and pluggable `DistributedStateProvider` (`APP_STATE_MODE=AUTO` stays 100% standalone in-memory when `APP_REDIS_URL` is unset, and switches seamlessly to multi-replica Redis coordination when configured): cluster-wide Lua sliding-window QPS rate limiting, Pub/Sub (`ih:cache:invalidate`) cache & policy broadcasts, atomic `SET NX EX` / `GETDEL` anti-replay locks for `CLI_HITL` & OIDC, K8s `/api/v1/health/live` & `/ready` probes with graceful shutdown SIEM draining, a built-in Cluster HA Console, a production Helm Chart (`deploy/helm/intellihub/`), and active-active `docker-compose.ha.yml`.
- **Full-Stack 6-Language Support & Enterprise UX**: Automatic locale detection across English, Chinese, Russian, Japanese, Korean, and German (frontend + backend); unified table pagination, column pinning, and drag-resizing; backed by 112 automated unit tests, 28 E2E regression suites, Helm Lint, and CI i18n gates.

---

## Why IntelliHub? (Capability Comparison)

IntelliHub does not replace your Agent builders—it serves as the **enterprise supply-side AI capability hub and zero-trust governance control plane** underneath them:

| Capability | **IntelliHub** | Lightweight MCP Proxy / Gateway | MCP Directory / Registry | Agent Orchestration Platforms |
| :--- | :---: | :---: | :---: | :---: |
| **4-in-1 Asset Governance** (MCP + vMCP + Skill + CLI) | **Built-in** | MCP routing only | Metadata catalog only | App & prompt workflows |
| **Role-Based vMCP Bundles & Dynamic Tool Search (65%+ Token Savings)** | **Built-in** | Partial | No | Manual per-app selection |
| **Zero-Code Legacy API Wrapping & Nacos Bidirectional Sync** | **Built-in** | Limited | No | Manual HTTP plugin setup |
| **Managed Enterprise CLI (`ih` Zero-Disk Launcher + Cloud Sandbox)** | **Built-in** | No | No | No |
| **OWASP Runtime Guard** (Anti-Rug-Pull / PII & Secret Redline / SSRF) | **Built-in** | Basic auth & rate limit | No | Basic content filter |
| **Visual BPMN 2.0 Multi-Stage Approval, SoD & High-Risk HITL** | **Built-in** | No | No | Basic workflow prompt |
| **Full-Chain Trace Waterfall, 3D Health Ratings & Real-Time SIEM** | **Built-in** | Access logs only | No | Chat-level traces |
| **Official MCP Registry API (`/v1/servers`)** | **Built-in** | Rare | Core feature | No |
| **Enterprise IAM, OIDC PKCE SSO, `dataScope` Isolation & 6 Languages** | **Built-in** | Limited | Limited | Edition-dependent |
| **Deployment Footprint** | **Single-Port `8080` & K8s HA** | Proxy binary | Registry service | Multi-service stack |

---

## System Architecture

> 💡 **Live Interactive Architecture**: Inspect real source nodes, routing contracts, table schemas, and animated business flows → **[Open Interactive Diagram](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html)**

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/architecture.svg" alt="IntelliHub Full-Stack System Architecture" width="100%" />
  </a>
</p>

---

## Documentation & Resources

| Resource | Description | Link |
| :--- | :--- | :--- |
| **Official Website (6 Languages)** | GitHub Pages product homepage | <https://yuyang-lion.github.io/IntelliHub/> |
| **Interactive Architecture** | Clickable source nodes + animated core flows | [Live Demo](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [SVG](./docs/assets/architecture.svg) |
| **Product User Manual** | Portal/Console guides, IDE/CLI setup & ops troubleshooting | [docs/intellihub_user_manual.md](./docs/intellihub_user_manual.md) |
| **Release Notes** | Full version-by-version changelog & release history | [GitHub Releases](https://github.com/yuyang-lion/IntelliHub/releases) |

---

## Quick Start

### Docker Compose (Standalone / 2-Replica HA) & Kubernetes Helm
```bash
git clone https://github.com/yuyang-lion/IntelliHub.git
cd IntelliHub
cp .env.example .env   # Edit DB password, random secrets, and APP_INIT_PASSWORD (set APP_INIT_MUST_CHANGE_PASSWORD=true in prod)

# Standalone (MySQL 8.0 + single-port 8080)
docker compose up -d --build

# 2-Replica Active-Active HA (app-1 + app-2 + Nginx + Redis 7 + MySQL 8.0)
docker compose -f docker-compose.ha.yml up -d --build

# Kubernetes Production Helm Chart (Deployment / HPA / PDB / Ingress / Probes)
helm upgrade --install intellihub ./deploy/helm/intellihub --namespace intellihub --create-namespace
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
  -H "Authorization: Bearer ih_pat_your_personal_access_token" \
  -H "Content-Type: application/json" \
  -d '{"jsonrpc":"2.0","id":1,"method":"tools/list"}'
```

---

## Frequently Asked Questions (FAQ)

<details>
<summary><strong>Q1. How does IntelliHub relate to Agent builders like Dify, Coze, or LangGraph?</strong></summary>

They are **complementary layers**: Agent builders focus on prompt engineering and conversational orchestration, while IntelliHub provides the **enterprise supply-side governance & zero-trust gateway** underneath—unifying MCP servers, vMCP bundles, AI Skills, and CLIs with BPMN 2.0 approvals, anti-Rug-Pull protection, PII/secret redaction, distributed trace waterfalls, and SIEM export. Your Agents and AI IDEs simply connect to IntelliHub's governed endpoints.
</details>

<details>
<summary><strong>Q2. How does vMCP Dynamic Tool Search work, and why does it cut token usage by 65%+?</strong></summary>

Instead of injecting dozens or hundreds of raw tool JSON schemas into every LLM prompt, a vMCP bundle (`/mcp/bundle/{code}`) with Dynamic Tool Search exposes only two lightweight meta-tools: <code>discover_tools</code> and <code>invoke_tool</code>. Agents search for relevant authorized tools on demand and invoke them transparently—slashing prompt token overhead by 65%+ and eliminating 80-tool client warnings in IDEs like Cursor and WorkBuddy.
</details>

<details>
<summary><strong>Q3. How does IntelliHub govern enterprise CLIs without writing secrets to developer machines?</strong></summary>

Upstream CLI credentials (e.g., KubeConfig, cloud keys, internal API tokens) are stored AES-256-GCM encrypted on the server. When developers run commands via the managed <code>ih</code> launcher, credentials are injected ephemerally in memory and wiped immediately on exit. Commands matching <code>HIGH_RISK</code> guardrails pause for async HITL approval and receive a single-use 60-second credential token (replay attempts strictly return `409`).
</details>

<details>
<summary><strong>Q4. How do I onboard existing REST APIs or Spring Cloud / Dubbo microservices?</strong></summary>

No code changes are required. Import OpenAPI specs in the Zero-Code API-to-MCP engine, or connect your **Nacos** clusters/namespaces to pull existing microservices and OpenAPI docs into BPMN-approved MCP servers—and optionally push approved, healthy MCPs and Skills back to Nacos AI Registry.
</details>

<details>
<summary><strong>Q5. Can IntelliHub run in an air-gapped intranet without Redis?</strong></summary>

Yes. IntelliHub ships as a **single-port (`8080`)** embedded deployment requiring only MySQL 8.0 via Docker Compose or `./scripts/build-and-start.sh`, with zero public internet or Redis prerequisites.
</details>

<details>
<summary><strong>Q6. Does it support the official MCP Registry API, popular AI IDEs, and enterprise SIEMs?</strong></summary>

Yes. It exposes a standards-compatible read-only MCP Registry API (`GET /v1/servers` following `mcp-registry/v0.1`), provides 1-click config generation for `Cursor`, `WorkBuddy`, `Claude Code`, `Antigravity`, `Dify`, and custom clients, and streams audit events in real time via `WEBHOOK_JSON`, `SPLUNK_HEC`, `OTLP_HTTP`, and `SYSLOG_HTTP`.
</details>

---

## Contact

For enterprise deployment inquiries, architecture discussions, or collaboration, feel free to reach out:

- **Email**: [bjauto@gmail.com](mailto:bjauto@gmail.com)
- **Issues & Feedback**: [GitHub Issues](https://github.com/yuyang-lion/IntelliHub/issues)

---

## License

This project is licensed under the **[GNU Affero General Public License v3.0 (AGPLv3)](./LICENSE)**.
