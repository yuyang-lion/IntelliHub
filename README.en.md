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

**IntelliHub (智枢)** is an enterprise-grade unified governance, zero-trust gateway, and distribution platform for **MCP (Model Context Protocol)** tools and **AI Skills (`SKILL.md`)**. Built with Vue 3, Spring Boot 3, MyBatis-Plus, MySQL 8.0, and `bpmn-js`, it ships as a single-port (`8080`) production architecture out of the box.

## Key Capabilities

- **Zero-Trust MCP Gateway & Publish Hard-Lock**: Streamable HTTP / SSE & JSON-RPC 2.0 with OAuth 2.1 + OBO isolation, Context Narrowing, **24h dual-active key rotation**, and strict `PUBLISHED && LISTED` marketplace/gateway enforcement.
- **Dynamic Categories & Bi-Directional App Governance**: Manage `sys_category` live across `C02`/`C08`, inspect provided/subscribed MCPs per app in `C01`, filter by app in `P01`, and install `SKILL.md` bundles in 1 click (**CLI / IDE JSON / Git / Zip**).
- **2-Layer BPMN 2.0 Governance & Unified Process Center**: Streamlined `CATEGORY > ORG > GLOBAL` routing with built-in route simulator (`C07`), unified inbox (`P06`, merged with `C04` 4-step gateway probe), and SoD enforcement.
- **Dual-Engine AI Playground + HITL**: Mount up to 3 Skills and 5 Remote MCPs together across AES-256 encrypted LLM providers (`C09`), with mandatory **Human-in-the-Loop** approval for high-risk actions.
- **Enterprise IAM & 3-Tab Full-Stack Audit Center**: Real-time DB org member counts (`I01`/`I02`), strict JWT Bearer filter (`AuthSessionFilter`), append-only `sys_audit_log` with recursive secret masking, **Before/After JSON Diff drawer**, and CSV/JSON export (`C06`).
- **Auto-Detected 6-Language i18n & Quality Gate**: OS/browser/server auto-locale (`APP_DEFAULT_LOCALE=auto`) across 6 languages, backed by **22 JUnit 5 unit tests + 12 E2E suites**.

## Full-Stack System Architecture

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/hero-banner.png" alt="IntelliHub v4.0 Full-Stack Architecture" width="100%" />
  </a>
</p>

## Documentation & Interactive Assets (v4.0)

| Asset | Description | Link |
| :--- | :--- | :--- |
| **Official Website (6 Languages)** | GitHub Pages product homepage | <https://yuyang-lion.github.io/IntelliHub/> |
| **Interactive Architecture** | 27 clickable nodes + 6 animated flows (28 MySQL tables) | [Live Demo](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [SVG](./docs/assets/architecture.svg) |
| **Product User Manual (v4.0)** | End-to-end Portal/Console guides & troubleshooting | [docs/intellihub_user_manual.md](./docs/intellihub_user_manual.md) |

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
