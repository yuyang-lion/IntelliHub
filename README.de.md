<div align="center">

<img src="./docs/assets/logo.svg" width="88" height="88" alt="IntelliHub Logo" />

# IntelliHub · 智枢

**Enterprise MCP-, Skill- & CLI-Governance-Plattform**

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

**IntelliHub (智枢)** ist eine unternehmensweite Governance-, Zero-Trust-Gateway-, **Distributed-Trace-Wasserfall-**, **Nacos-Service-/OpenAPI-Bidirektional-Sync-**, **OWASP-MCP-Laufzeitschutz-**, **SIEM-Echtzeit-Observability-** und Verteilungsplattform für **MCP (Model Context Protocol)**-Tools, **virtuelle MCP-Bundles (vMCP)**, **AI-Skills (`SKILL.md`)** und **Enterprise-CLIs**. Entwickelt mit Vue 3, Spring Boot 3, MyBatis-Plus, MySQL 8.0 (**47 Tabellen**) und `bpmn-js`, einsatzbereit als Single-Port-Architektur (`8080`).

## Kernfunktionen (v4.8)

- **Distributed Trace-Wasserfall & Latenz-/Risikoprofil (Neu in v4.8)**: Erfasst automatisch Millisekunden-Spans über vMCP, MCP-Gateway, Vertragsprüfung, SSRF, API/CLI-Sandbox und PII-Schwärzung (`trace_span` #47) mit obligatorischer Secret-/PII-Maskierung vor dem Speichern. Audit-Tab 6 bietet Gantt-Wasserfall-Modal (1-Klick-Drilldown), P95/P99-Slow-Tool-Rankings und Abteilungs-Risikoprofile.

- **Nacos-Service- / OpenAPI-Bidirektional-Sync (Neu in v4.7)**: Nativ in die No-Code-API-zu-MCP-Engine integriert. Verwaltet Nacos-Cluster, Namespaces und Auth-Tokens (AES-256-verschlüsselt + `OutboundUrlGuard`-SSRF-Prüfung), zieht Spring-Cloud-/Dubbo-Microservices samt OpenAPI-Dokumenten und erzeugt per 1-Klick kontrollierte `API_WRAPPER`-MCPs inkl. BPMN-2.0-Freigabe (`MNC*`). Umgekehrt lassen sich freigegebene (`PUBLISHED & LISTED`, nicht gesperrte) MCPs & Skills im Standardformat `nacos-ai-registry/v1` mit Live-JSON-Vorschau zurück in die Nacos AI Registry pushen.

- **SIEM-Echtzeit-Export + Transparente 3D-Asset-Gesundheit + Offizielle MCP Registry API (Neu in v4.6)**: ① **SIEM-Export (Audit-Tab 5)**: Asynchrones Streaming über `WEBHOOK_JSON`, `SPLUNK_HEC`, `OTLP_HTTP` und `SYSLOG_HTTP` mit AES-256-Token-Verschlüsselung, `OutboundUrlGuard`-SSRF-Prüfung und Test-Diagnose; ② **Transparente 0→100 3D-Gesundheitsbewertung & Prüfbericht**: Vollständig aufgeschlüsselte `checks` (Sicherheit/Stabilität/Wartung; Guardrail-Blocks senken die Stabilität nicht) sowie **100 % echte 7-Tage-DB-Trends** als kompakte Marktplatz-Badges und aufklappbare Prüfberichte für MCP, Skill und CLI; ③ **Offizielle MCP Registry API**: `GET /v1/servers` & `/v1/servers/{namespace}/{name}` (`mcp-registry/v0.1`) mit automatischer Ausblendung gesperrter MCPs.

- **OWASP MCP Laufzeit-Inhalts- & Vertragsschutz (Neu in v4.5)**: Sperrt bei Freigabe deterministische SHA-256-Tool-Vertrags-Baselines und erkennt mehrsprachige Prompt-Injection-/Rug-Pull-Angriffe; manipulierte MCPs werden sofort gesperrt (`403 CONTRACT_DRIFT_BLOCKED`), während verknüpfte vMCP-Bundles **lokale Isolation pro MCP** anwenden (gesunde Tools laufen weiter), inkl. Zeilen-Diff, BPMN-2.0-Neufreigabe sowie **Echtzeit-PII- & Geheimnis-Schwärzung** (gesperrte Secret-Redline, ReDoS-Schutz & Live-Simulator).

- **Virtuelle MCP-Bundles (vMCP) & Dynamische Tool-Suche (Neu in v4.4)**: Bündelt kuratierte Tools aus nativen MCPs, API-Proxys und CLI-Wrappern unter **1 einheitlichen Endpunkt (`/mcp/bundle/{code}`)** pro Rolle inkl. Zero-Touch-Hot-Reload, **Dynamic Tool Search** (nur 2 Meta-Tools statt >80, 65%+ Token-Ersparnis), **Preview as User** + Sicherheits-Topologie, Duplikat-Warnung und bedingter BPMN-Freigabe.

- **Enterprise CLI-Management-Plattform (Neu in v4.3)**: Einheitliche Governance für interne, kommerzielle und Open-Source-CLIs mit **4-Zustands-Dynamikformular** (Herkunft × Distribution × Ausführungsmodus + echter Binary-Upload & SHA-256), **zwingender BPMN-2.0-Freigabe**, Multi-Version-Switch/Rollback/Recall und **Plattform-Update-Service** (`Bearer ih_pat_*`). Kombiniert lokale `ih`-Zero-Disk-Credential-Injektion mit steckbarer Cloud-Sandbox `CliSandboxExecutor` (`AUTO | SUBPROCESS | DOCKER`, Secret-Maskierung), 4-stufigen Subcommand-Guardrails, **1-Klick CLI→Skill & CLI→MCP (`CLI_WRAPPER` Gateway-Bridge)** sowie `OutboundUrlGuard`-Prüfung.
- **Konfigurierbare Ziel-Clients (Neu in v4.3)**: Zentrale Pflege von `Cursor`, `WorkBuddy`, `Claude Code`, `Antigravity`, `Dify` und eigenen Clients inkl. Verzeichnis- & Befehls-Templates mit Live-Sync zum Skill- & CLI-Marktplatz.
- **Zero-Trust MCP-Gateway & OIDC PKCE SSO**: Streamable HTTP / SSE & JSON-RPC 2.0, App-API-Keys (`app_live_*`) + PATs (`ih_pat_*`), Standard-OIDC PKCE (S256) + JWKS RS256, DB-gestützte Sperre (HTTP 423) und Multi-Tab-401-Sync.
- **SSRF-Egress-Schutz, No-Code API-zu-MCP & 6-Tab-Audit**: `OutboundUrlGuard` (schützt API-Proxys, CLI-Quellen, SIEM-Ziele & Nacos-Server), dynamisches RBAC, globale Tabellen-Pagination/Spalten-Pinning, 6-Tab-Audit (MCP / CLI / Admin-Diff / Sicherheit / SIEM / Trace-Wasserfall) sowie **93 JUnit-5-Tests + 24 E2E + 6-Sprachen-Gate (682×5)**.

## Schnellstart

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/architecture.svg" alt="IntelliHub v4.8 Architecture" width="100%" />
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
