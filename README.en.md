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

### 1. Unified AI Capability Center & Marketplaces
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

### 5. Full-Chain Observability, Health Ratings & SIEM Audit
- **6-Tab Append-Only Audit Center**: Covers MCP calls, CLI executions & updates, Admin Before/After JSON Diff, Security & Login alerts, SIEM streaming, and Distributed Traces with recursive secret masking and CSV/JSON export.
- **Distributed Trace Waterfalls & Risk/Latency Profiles**: Automatically captures millisecond spans across vMCP, MCP gateway, contract guard, SSRF firewall, API/CLI upstream, and PII redaction with pre-write secret scrubbing; provides 1-click Gantt waterfall drill-down, bottleneck detection, P95/P99 slow-tool rankings, and department risk breakdowns.
- **Transparent 3D Asset Health & Policy Topology**: Itemized 0→100 scoring across Security, Stability, and Maintenance with 100% real 7-day DB trends (guardrail blocks never penalize stability) and a 4-stage visual Security Policy Topology on every MCP detail page.
- **Real-Time SIEM Export**: Streams audit events over `WEBHOOK_JSON`, `SPLUNK_HEC`, `OTLP_HTTP`, and `SYSLOG_HTTP` with AES-256 encrypted tokens, bounded async queues, exponential backoff retry, and connectivity diagnostics.

### 6. Dual-Engine AI Playground, i18n & Single-Port Delivery
- **AI Playground**: Mount multiple Skills and Remote MCPs simultaneously against encrypted multi-provider LLMs with mandatory HITL confirmation for high-risk tools.
- **Full-Stack 6-Language Support & Enterprise UX**: Automatic locale detection across English, Chinese, Russian, Japanese, Korean, and German (frontend + backend); unified table pagination, column pinning, and drag-resizing; backed by automated unit tests, full-stack E2E regression suites, and CI i18n gates.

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
  -H "Authorization: Bearer ih_pat_your_personal_access_token" \
  -H "Content-Type: application/json" \
  -d '{"jsonrpc":"2.0","id":1,"method":"tools/list"}'
```

## License

This project is licensed under the **[GNU Affero General Public License v3.0 (AGPLv3)](./LICENSE)**.
