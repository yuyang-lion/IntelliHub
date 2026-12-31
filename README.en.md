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

**IntelliHub (智枢)** is an enterprise-grade unified governance, zero-trust gateway, **OWASP MCP runtime content guard**, SSRF egress firewall, and distribution platform for **MCP (Model Context Protocol)** tools, **Virtual Aggregated MCPs (vMCP)**, **AI Skills (`SKILL.md`)**, and **Enterprise CLIs**. Built with Vue 3, Spring Boot 3, MyBatis-Plus, MySQL 8.0 (**43 tables**), and `bpmn-js`, it ships as a single-port (`8080`) production architecture out of the box.

## Key Capabilities (v4.5)

- **OWASP MCP Runtime Content & Contract Protection (New in v4.5)**: Completes the zero-trust triad (Admission BPMN + Egress SSRF + Runtime Guard) aligned with OWASP MCP Top 10 (`MCP-01` Tool Poisoning / Rug-Pull & `MCP-05` Sensitive Data Leakage). ① **Anti-Rug-Pull Circuit Breaker & vMCP Local Isolation**: Locks deterministic SHA-256 tool-contract baselines upon approval and scans for multi-language prompt injection / exfiltration signatures; compromised MCPs are immediately circuit-broken (`403 CONTRACT_DRIFT_BLOCKED`) while linked vMCP Role Bundles apply **local per-MCP isolation** (hiding only the poisoned source's tools so healthy tools keep running), backed by side-by-side Diff inspection, refusal of direct trust on poisoned contracts, and BPMN 2.0 re-approval. ② **Real-Time Response PII & Secret Redaction Middleware**: Masks sensitive fields (mobile, ID card, bank card, email) and enforces a **locked Secret Redline** (`sk-*`, `AKIA*`, `ih_pat_*`, PEM keys — non-disableable even in Observe mode) plus ReDoS-safe custom regex rules and a zero-side-effect **Live Guard Simulator**.

- **Virtual Aggregated MCP (vMCP / Role Bundles) & Dynamic Tool Discovery (New in v4.4)**: Bundle curated tools from Native MCPs, API-to-MCP proxies, and CLI wrappers into **1 unified Streamable HTTP endpoint** (`/mcp/bundle/{bundleCode}`) per role with conflict-safe domain prefixes and zero-touch hot reload. Toggle between **Direct Exposure** and **Dynamic Tool Search** (exposing only 2 meta-tools — `intellihub_search_tools` with live domain capability summary + `intellihub_call_tool` — eliminating 80-tool client warnings & cutting token usage by 65%+). Includes **Preview as User** + visual policy topology, 1-config employee onboarding, duplicate-mount hints on MCP detail pages, and conditional BPMN 2.0 approval (`WF_GLOBAL_BUNDLE_PUBLISH`).

- **Enterprise CLI Management Platform (New in v4.3)**: Govern **Internal + Commercial Vendor + Open Source** CLIs with a **4-state dynamic creation form** (`Source Origin × Distribution × Execution Mode` + real binary artifact upload & SHA-256 verification), **mandatory BPMN 2.0 release approval** (`WF_GLOBAL_CLI_PUBLISH`), unified multi-version atomic switch/rollback/recall, and a **Platform CLI Update Service** (local old CLIs authenticate via `Bearer ih_pat_*` to check/download SHA-256 verified updates on macOS/Linux Bash 3.2+). Combines **local `ih` zero-disk credential injection** + **pluggable real cloud sandbox `CliSandboxExecutor` (`AUTO | SUBPROCESS | DOCKER`, no `sh -c`, timeout kill, stdout secret redaction)**, 4-level subcommand guardrails, **1-click CLI → Skill** and **CLI → MCP (`CLI_WRAPPER` real gateway/inspector/playground bridge)**, plus `OutboundUrlGuard` egress validation and dedicated CLI audit trails.
- **Customizable Target Client Management (New in v4.3)**: Manage built-in (`Cursor`, `WorkBuddy`, `Claude Code`, `Antigravity`, `Dify`) and custom AI IDEs / desktop agents with global/project install paths and CLI templates synced live to Skill Plaza & CLI Detail; includes full Streamable HTTP `capabilities` handshake compatibility for WorkBuddy and modern MCP clients.
- **Zero-Trust MCP Gateway & Layered Credentials**: Streamable HTTP / SSE & JSON-RPC 2.0 with enterprise App API Keys (`app_live_*`), Personal Access Tokens (`ih_pat_*`), **24h dual-active key rotation**, and strict `PUBLISHED && LISTED` enforcement.
- **Enterprise OIDC PKCE SSO & Hardened Production Auth**: Standards-compliant **OIDC Authorization Code + PKCE (S256) + JWKS RS256** with `attrMapping` & `ssoAutoProvision`; production mode (`APP_DEMO_MODE=false`) blocks simulated logins, protects built-in super-admin, enforces **DB-backed lockout (HTTP 423)**, dynamic `sessionTtlHours`, PBKDF2 migration, and cross-tab 401 sync.
- **Network & Outbound Egress Security (SSRF) + Zero-Code API-to-MCP**: Built-in `OutboundUrlGuard` with 4 non-bypassable SSRF baselines guarding both API proxy upstreams and CLI external download/mirror URLs; unified `asset_version` workbench across MCPs, Skills & CLIs.
- **Dynamic RBAC, 4-Tab Audit & 6-Language Gate**: DB-driven permission menus (`iam_permission_menu`) enforced across router, filter & `dataScope`; unified pagination + column pinning/resizing across all tables; 4-Tab append-only audit center (MCP / CLI / Admin Diff / Security); backed by **78 JUnit 5 unit tests + 21 E2E suites + 6-language gate (`111×6` + `643×5` UI dictionary)**.

## Full-Stack System Architecture

> 💡 **Live Interactive Architecture**: Explore **33 real source nodes**, instant keyword filtering, and **9 animated core business flows** → **[Open Interactive Diagram](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html)**

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/architecture.svg" alt="IntelliHub v4.5 Full-Stack Architecture" width="100%" />
  </a>
</p>

## Documentation & Interactive Assets (v4.5)

| Asset | Description | Link |
| :--- | :--- | :--- |
| **Official Website (6 Languages)** | GitHub Pages product homepage | <https://yuyang-lion.github.io/IntelliHub/> |
| **Interactive Architecture** | 33 clickable nodes + 9 animated flows (43 MySQL tables) | [Live Demo](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [SVG](./docs/assets/architecture.svg) |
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
