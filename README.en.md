<div align="center">

<img src="./docs/assets/logo.svg" width="88" height="88" alt="IntelliHub Logo" />

# IntelliHub · 智枢

**Enterprise MCP & Skill Management Platform**

[简体中文](./README.md) | **English** | [Русский](./README.ru.md) | [日本語](./README.ja.md) | [한국어](./README.ko.md) | [Deutsch](./README.de.md)

[Website](https://yuyang-lion.github.io/IntelliHub/) · [Interactive Architecture](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [Live Prototype](https://yuyang-lion.github.io/IntelliHub/prototype/intellihub_prototype.html) · [User Manual](./docs/intellihub_user_manual.md) · [Tech Spec](./docs/intellihub_spec_v4.0.md)

[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](./LICENSE)
[![Vue 3](https://img.shields.io/badge/Frontend-Vue_3_+_Vite_6-42b883.svg)](./frontend-vue)
[![Spring Boot 3](https://img.shields.io/badge/Backend-Spring_Boot_3_+_Java_17-6db33f.svg)](./backend-java)
[![MySQL 8.0](https://img.shields.io/badge/Database-MySQL_8.0-4479a1.svg)](./backend-java/src/main/resources/sql/schema.sql)
[![Docker](https://img.shields.io/badge/Deploy-Docker_Compose-2496ed.svg)](./docker-compose.yml)

</div>

---

**IntelliHub (智枢)** is an enterprise-grade unified governance, zero-trust gateway, and distribution platform for **MCP (Model Context Protocol)** tools and **AI Skills (`SKILL.md`)**. Built with Vue 3, Spring Boot 3, MyBatis-Plus, MySQL 8.0, and `bpmn-js`, it ships as a single-port (`8080`) production architecture out of the box.

## Key Capabilities

- **Zero-Trust MCP Gateway**: Streamable HTTP / SSE & JSON-RPC 2.0 with OAuth 2.1 + OBO isolation, Context Narrowing tool whitelists, DLP redaction, and **24h dual-active key rotation**.
- **Progressive Skill Hub (`SKILL.md`)**: Multi-file directory tree preview, Prompt Injection & script AST security scanning, plus 1-click **CLI / IDE JSON / Git / offline Zip** installation for Cursor, Claude Code, Antigravity, and Dify.
- **BPMN 2.0 Workflow & Process Center**: Visual `bpmn-js` workflow designer, unified inbox/delegation center (`P06`), Separation of Duties (SoD) enforcement, and automated `ServiceTask` publishing.
- **Dual-Engine AI Playground + HITL**: Mount up to 3 Skills and 5 Remote MCPs together across AES-256 encrypted LLM providers (`C09`), with mandatory **Human-in-the-Loop** approval for high-risk actions.
- **Enterprise IAM & Full Audit Trail**: Strict JWT Bearer filter (`AuthSessionFilter`), instant session revocation on account lock/close, TraceID/MessageID lineage, and CSV audit export.
- **6-Language Internationalization**: Built-in live switching across Chinese, English, Russian, Japanese, Korean, and German.

## Documentation & Interactive Assets (v4.0)

| Asset | Description | Link |
| :--- | :--- | :--- |
| **Official Website (6 Languages)** | GitHub Pages product homepage | <https://yuyang-lion.github.io/IntelliHub/> |
| **Interactive Architecture** | 22 clickable nodes + 4 animated business flows | [Live Demo](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) |
| **Interactive Prototype (v4.0)** | All 18 Portal & Console screens with API/DB mapping | [Live Demo](https://yuyang-lion.github.io/IntelliHub/prototype/intellihub_prototype.html) |
| **Product Requirements (PRD v4.0)** | Role matrix, 18-screen UX specs & acceptance criteria | [docs/intellihub_prd_v4.0.md](./docs/intellihub_prd_v4.0.md) |
| **Technical Spec (Spec v4.0)** | Architecture, JWT security, 8 controllers & 26 MySQL tables | [docs/intellihub_spec_v4.0.md](./docs/intellihub_spec_v4.0.md) |
| **Product User Manual (v4.0)** | End-to-end Portal/Console guides & troubleshooting | [docs/intellihub_user_manual.md](./docs/intellihub_user_manual.md) |

## Quick Start

### Docker Compose (Recommended)
```bash
git clone https://github.com/yuyang-lion/IntelliHub.git
cd IntelliHub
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
