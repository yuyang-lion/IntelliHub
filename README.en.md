<div align="center">

<img src="./docs/assets/logo.svg" width="88" height="88" alt="IntelliHub Logo" />

# IntelliHub · 智枢

**Enterprise MCP & Skill Management Platform**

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

**IntelliHub (智枢)** is an enterprise-grade unified governance, zero-trust gateway, SSRF egress firewall, and distribution platform for **MCP (Model Context Protocol)** tools and **AI Skills (`SKILL.md`)**. Built with Vue 3, Spring Boot 3, MyBatis-Plus, MySQL 8.0 (32 tables), and `bpmn-js`, it ships as a single-port (`8080`) production architecture out of the box.

## Key Capabilities (v4.1)

- **Zero-Trust MCP Gateway & Layered Credentials**: Streamable HTTP / SSE & JSON-RPC 2.0 with enterprise App API Keys (`app_live_*`), Personal Access Tokens (`ih_pat_*`), **24h dual-active key rotation**, and strict `PUBLISHED && LISTED` enforcement.
- **Network & Outbound Egress Security (SSRF Protection)**: Built-in `OutboundUrlGuard` with 4 non-bypassable SSRF baselines, Default-Safe / Allowlist-Only modes, Enforce vs. Dry-Run switching, live URL tester, domain & HTTPS certificate registry, and BPMN-approved network access requests.
- **Zero-Code API-to-MCP Engine & Multi-Version Workbench**: Import OpenAPI / manual HTTP / gateway APIs with AES-256 encrypted upstream credentials and real HTTP proxy forwarding under `/mcp/v1/{mcpCode}`; unified `asset_version` workbench for atomic BPMN upgrades and 1-click rollback across MCPs & Skills.
- **Dynamic RBAC, Login & Security, & Org-Tree Picker**: DB-driven permission menus (`iam_permission_menu`) enforced end-to-end across router, filter, controllers & `dataScope`; Roles & Permissions with org-tree batch member picker & structured SoD; 3-Tab **Login & Security** (SSO CRUD with AES-256 secrets, enforce-SSO + super-admin emergency login, self-kick protected active sessions) synced live to `/login`.
- **Enterprise Table UX & 3-Tab Full-Stack Audit**: Unified pagination across all 23 tables plus global column pinning (left/right freeze), drag-to-resize column widths, `⚙ Column Settings` persistence; append-only `sys_audit_log` with recursive secret masking, **Before/After JSON Diff drawer**, and CSV/JSON export.
- **Auto-Detected 6-Language i18n & Quality Gate**: OS/browser/server auto-locale (`APP_DEFAULT_LOCALE=auto`) across 6 languages, backed by **41 JUnit 5 unit tests + 16 E2E suites**.

## Full-Stack System Architecture

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/hero-banner.png" alt="IntelliHub v4.1 Full-Stack Architecture" width="100%" />
  </a>
</p>

## Documentation & Interactive Assets (v4.1)

| Asset | Description | Link |
| :--- | :--- | :--- |
| **Official Website (6 Languages)** | GitHub Pages product homepage | <https://yuyang-lion.github.io/IntelliHub/> |
| **Interactive Architecture** | 27 clickable nodes + 6 animated flows (32 MySQL tables) | [Live Demo](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [SVG](./docs/assets/architecture.svg) |
| **Product User Manual** | End-to-end Portal/Console guides & troubleshooting | [docs/intellihub_user_manual.md](./docs/intellihub_user_manual.md) |

## Quick Start

### Docker Compose (Recommended)
```bash
git clone https://github.com/yuyang-lion/IntelliHub.git
cd IntelliHub
cp .env.example .env   # Edit database password and random secrets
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
