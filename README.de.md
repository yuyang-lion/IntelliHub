<div align="center">

<img src="./docs/assets/logo.svg" width="88" height="88" alt="IntelliHub Logo" />

# IntelliHub · 智枢

**Enterprise MCP- & Skill-Management-Plattform**

[简体中文](./README.md) | [English](./README.en.md) | [Русский](./README.ru.md) | [日本語](./README.ja.md) | [한국어](./README.ko.md) | **Deutsch**

[Website](https://yuyang-lion.github.io/IntelliHub/) · [Interaktive Architektur](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [Benutzerhandbuch](./docs/intellihub_user_manual.md)

[![CI](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml/badge.svg)](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml)
[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](./LICENSE)
[![Vue 3](https://img.shields.io/badge/Frontend-Vue_3_+_Vite_6-42b883.svg)](./frontend-vue)
[![Spring Boot 3](https://img.shields.io/badge/Backend-Spring_Boot_3_+_Java_17-6db33f.svg)](./backend-java)
[![MySQL 8.0](https://img.shields.io/badge/Database-MySQL_8.0-4479a1.svg)](./backend-java/src/main/resources/sql/schema.sql)
[![Docker](https://img.shields.io/badge/Deploy-Docker_Compose-2496ed.svg)](./docker-compose.yml)

</div>

---

**IntelliHub (智枢)** ist eine unternehmensweite Governance-, Zero-Trust-Gateway-, SSRF-Egress- und Verteilungsplattform für **MCP (Model Context Protocol)**-Tools und **AI-Skills (`SKILL.md`)**. Entwickelt mit Vue 3, Spring Boot 3, MyBatis-Plus, MySQL 8.0 (33 Tabellen) und `bpmn-js`, einsatzbereit als Single-Port-Architektur (`8080`).

## Kernfunktionen (v4.2)

- **Zero-Trust MCP-Gateway & Stufen-Credentials**: Streamable HTTP / SSE & JSON-RPC 2.0 mit App-API-Keys (`app_live_*`), persönlichen PATs (`ih_pat_*`), 24h-Dual-Key-Rotation und strikter `PUBLISHED && LISTED`-Freigabeprüfung.
- **Enterprise OIDC PKCE SSO & Produktions-Härtung**: Standardkonformes **OIDC Authorization Code + PKCE (S256) + JWKS RS256** mit `attrMapping` und `ssoAutoProvision`; Produktionsmodus (`APP_DEMO_MODE=false`) blockiert simulierte Logins, erzwingt DB-gestützte Multi-Replica-Sperre (**HTTP 423**), dynamische `sessionTtlHours`, PBKDF2-Passwortmigration (`APP_INIT_PASSWORD`) und Multi-Tab-401-Sync.
- **Netzwerk- & Outbound-SSRF-Schutz**: `OutboundUrlGuard` mit 4 nicht umgehbaren SSRF-Baselines, Default-Safe / Allowlist-Only-Richtlinien, Block- vs. Dry-Run-Modus, Live-URL-Tester, Domain-/HTTPS-Zertifikatsverwaltung und BPMN-2.0-genehmigten Netzwerkanträgen.
- **No-Code API-zu-MCP & Multi-Version-Workbench**: OpenAPI-, manuelle HTTP- und Gateway-APIs mit AES-256-verschlüsselten Zugangsdaten als echte HTTP-Proxys unter `/mcp/v1/{mcpCode}`; einheitliche Versionsverwaltung mit BPMN-Umschaltung und 1-Klick-Rollback für MCPs & Skills.
- **Dynamisches RBAC, 3-Tab-Audit & 6 Sprachen**: DB-gesteuerte Berechtigungsmenüs (`iam_permission_menu`), Org-Baum-Mehrfachauswahl mit Live-SoD-Sperre, globale Tabellen-Pagination/Spalten-Pinning, Before/After-Diff-Audit, `APP_DEFAULT_LOCALE=auto` und **50 JUnit-5-Tests + 16 E2E-Suites**.

## Schnellstart

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/hero-banner.png" alt="IntelliHub v4.2 Architecture" width="100%" />
  </a>
</p>

```bash
# Docker Compose
git clone https://github.com/yuyang-lion/IntelliHub.git
cd IntelliHub
cp .env.example .env   # DB-Passwort und Zufallsschlüssel setzen
docker compose up -d --build
# http://127.0.0.1:8080 öffnen
```

```bash
# Lokaler Single-Port-Start
cp .env.example .env
./scripts/build-and-start.sh
```

## Lizenz

Dieses Projekt steht unter der **[GNU Affero General Public License v3.0 (AGPLv3)](./LICENSE)**.
