<div align="center">

<img src="./docs/assets/logo.svg" width="88" height="88" alt="IntelliHub Logo" />

# IntelliHub · 智枢

**Enterprise MCP-, AI-Skill- & CLI-Governance-Plattform**

[简体中文](./README.md) | [English](./README.en.md) | [Русский](./README.ru.md) | [日本語](./README.ja.md) | [한국어](./README.ko.md) | **Deutsch**

[Website](https://yuyang-lion.github.io/IntelliHub/) · [Interaktive Architektur](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [Benutzerhandbuch](./docs/intellihub_user_manual.md) · [Releases](https://github.com/yuyang-lion/IntelliHub/releases)

[![CI](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml/badge.svg)](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/yuyang-lion/IntelliHub?color=2563eb)](https://github.com/yuyang-lion/IntelliHub/releases)
[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](./LICENSE)
[![Vue 3](https://img.shields.io/badge/Frontend-Vue_3_+_Vite_6-42b883.svg)](./frontend-vue)
[![Spring Boot 3](https://img.shields.io/badge/Backend-Spring_Boot_3_+_Java_17-6db33f.svg)](./backend-java)
[![MySQL 8.0](https://img.shields.io/badge/Database-MySQL_8.0-4479a1.svg)](./backend-java/src/main/resources/sql/schema.sql)
[![Docker](https://img.shields.io/badge/Deploy-Docker_Compose-2496ed.svg)](./docker-compose.yml)

</div>

---

**IntelliHub (智枢)** ist eine produktionsreife **Enterprise-Plattform für KI-Capability-Governance und Zero-Trust-Gateway-Betrieb**. Sie vereint **MCP-Server (Model Context Protocol), virtuelle MCP-Bundles (vMCP), AI-Skills (`SKILL.md`) und Enterprise-CLIs** in einem durchgängigen Lebenszyklus von Registrierung und Freigabe bis hin zu Laufzeitschutz und Full-Chain-Observability. Entwickelt mit Vue 3, Spring Boot 3, Java 17, MyBatis-Plus, MySQL 8.0 und `bpmn-js`, einsatzbereit im Single-Port-Betrieb (`8080`) mit 6 Sprachen.

> 📌 Versionsspezifische Neuerungen und Changelogs finden sich in den **[GitHub Releases](https://github.com/yuyang-lion/IntelliHub/releases)**.

## Plattformfunktionen im Überblick

- **4-Domänen-Online-Evaluation & LIVE-Ausführung (`/console/c16` · Neu in v5.2)**: Dedizierte Evaluierungsmodi für MCP, Skill, CLI und vMCP mit durchsuchbarer Plattform-Asset-Auswahl & 1-Klick-Einstieg aus allen 4 Asset-Tabellen, **JSON / JSONL / CSV / YAML**-Import inkl. Templates & automatischer Secret-/PII-Maskierung, Read-only-Fixtures, **DRY_RUN ↔ LIVE-Ausführung** (Hochrisiko-Schreibvorgänge automatisch ohne Seiteneffekte blockiert), Dual-Version-Diff-Matrix & BPMN-Freigabe-Gate.
- **Einheitliche Mitarbeiter-Workbench (`/portal/workbench` · v5.1)**: Standard-Startseite nach dem Login mit vollständiger 8-teiliger Navigation, globaler `⌘K`-Suche (Live-Vorschläge & AI-Playground-Übergabe), linker Profil-/PAT-/7-Tage-Statistikleiste inkl. Einstellungs-Drawer, SoD-001-Freigabekarten mit **In-Place-Detaildialog**, 4-Tab-Capabilities und Empfehlungen.
- **4-in-1 KI-Capability-Center & Marktplätze**: Verwaltung von Remote- (Streamable HTTP/SSE) und Local-MCP-Servern inkl. JSON-RPC-2.0-Gateway & Tool Inspector, rollenbasierte **virtuelle MCP-Bundles (vMCP) & Dynamic Tool Search** (nur 2 Meta-Tools, >65 % Token-Ersparnis, Preview as User), `SKILL.md`-konformer **Skill-Marktplatz & konfigurierbare Ziel-Clients** sowie einheitliche **Enterprise-CLI-Plattform** (lokale `ih`-Zero-Disk-Credential-Injektion + asynchrones HITL, Cloud-Sandbox `SUBPROCESS`/`DOCKER`, 4-stufige Subcommand-Guardrails, PAT-Update-Service & 1-Klick CLI→Skill/MCP).
- **No-Code-Legacy-Integration & Ökosystem**: No-Code-API-zu-MCP-Wrapping via OpenAPI, **bidirektionaler Nacos-/OpenAPI-Sync** (Spring-Cloud-/Dubbo-Pull in BPMN-geprüfte MCPs und Reverse-Push freigegebener Assets in die Nacos AI Registry), offizielle **MCP Registry API (`GET /v1/servers`)** sowie gemeinsame Multi-Version-Workbench mit atomarem Switch und Rollback.
- **Zero-Trust-Sicherheit & OWASP-Laufzeitschutz**: App-API-Keys (`app_live_*`) & PATs (`ih_pat_*`) mit 24h-Dual-Active-Rotation, **Anti-Rug-Pull-SHA-256-Vertrags-Circuit-Breaker** mit lokaler vMCP-Isolation, **Echtzeit-PII- & gesperrte Secret-Redline-Schwärzung** (inkl. Simulator) sowie **SSRF-Egress-Firewall (`OutboundUrlGuard`)** zum Schutz von API-Proxys, Nacos, CLI-Quellen, OIDC & SIEM.
- **Enterprise-IAM, OIDC PKCE SSO, BPMN 2.0 & Kanal-Konnektoren**: Mehrstufige Organisationsstruktur, DB-gestütztes dynamisches RBAC mit `dataScope`-Isolation, SoD-Regeln, Standard-OIDC PKCE (S256) + JWKS RS256, DB-423-Sperre, integrierter `bpmn-js`-Workflow-Designer sowie ein minimalistisches **Kanal-Konnektoren**-Hub (Feishu/Slack/DingTalk/WeCom/Teams/Google Chat/Eigene Kanäle mit Enterprise App `App ID/Secret` & Webhook, echtem Verbindungstest) und 6-Sprachen-Mobile-H5-Freigabe (`/m/approve/:orderNo`).
- **Full-Chain-Observability, 3D-Gesundheit & SIEM**: 6-Tab-Audit-Center (MCP / CLI / Admin-Diff / Sicherheit / SIEM / **Distributed Trace-Wasserfall**), P95/P99-Slow-Tool- & Abteilungs-Risikoprofile, transparente 0→100 3D-Gesundheitsberichte mit Policy-Topologie sowie 4-Protokoll-**SIEM-Echtzeit-Streaming** mit begrenzter Queue & Retry.
- **Multi-Replica HA, K8s Helm, KI-Playground & 6 Sprachen**: Abhängigkeitsfreier JDK-RESP2-Redis-Client mit Auto-Fallback (`APP_STATE_MODE=AUTO`: ohne Redis sofort im Single-Node-Speicher, mit Redis inkl. Lua-QPS-Limit, Pub/Sub-Cache-/Policy-Invalidierung, atomaren HITL-Sperren & K8s `/health/live` & `/ready` Graceful Shutdown), Cluster-HA-Konsole, produktiver **Helm Chart (`deploy/helm/intellihub/`)**, 2-Replica-`docker-compose.ha.yml`, Dual-Engine-Playground mit HITL sowie 6-Sprachen-Support.

## Vergleich mit anderen Ansätzen

| Funktionsbereich | **IntelliHub** | Leichtgewichtiger MCP-Proxy | MCP-Registry | Allgemeine Agent-Plattformen |
| :--- | :---: | :---: | :---: | :---: |
| **4-in-1 KI-Asset-Governance** (MCP / vMCP / Skill / CLI) | **Integriert** | Nur MCP-Routing | Nur Katalog | Fokus App-/Flow-Bau |
| **vMCP-Rollen-Bundles & Dynamic Tool Search (>65 % Token-Ersparnis)** | **Integriert** | Teilweise | Nein | Manuelle Auswahl |
| **No-Code-API-Wrapping & bidirektionaler Nacos-Sync** | **Integriert** | Begrenzt | Nein | Manuelle Plugins |
| **Enterprise-CLI-Governance (Zero-Disk `ih` + Cloud-Sandbox)** | **Integriert** | Nein | Nein | Nein |
| **OWASP-Laufzeitschutz (Anti-Rug-Pull / PII & Secrets / SSRF)** | **Integriert** | Basis-Auth | Nein | Begrenzt |
| **BPMN 2.0, SoD, High-Risk-HITL, Trace-Wasserfall & SIEM** | **Integriert** | Nur Access-Logs | Nein | Chat-Traces |

## Häufig gestellte Fragen (FAQ)

<details>
<summary><strong>Q1. Wie grenzt sich IntelliHub von Agent-Plattformen wie Dify oder Coze ab?</strong></summary>
IntelliHub ergänzt Agent-Builder: Während diese Prompts und Konversations-Workflows orchestrieren, liefert IntelliHub darunter die zentrale Enterprise-Governance für MCP, vMCP, Skills und CLIs inkl. BPMN-Freigaben, Zero-Trust-Gateway, OWASP-Laufzeitschutz und SIEM-Audit.
</details>

<details>
<summary><strong>Q2. Wie spart Dynamic Tool Search in vMCP über 65 % Kontext-Tokens?</strong></summary>
Statt Dutzende Tool-Schemas bei jedem Prompt mitzusenden, exponiert ein vMCP-Bundle nur zwei Meta-Tools (<code>discover_tools</code> und <code>invoke_tool</code>). Der Agent lädt gezielt die benötigten Tools nach und vermeidet Client-Tool-Limits.
</details>

<details>
<summary><strong>Q3. Funktioniert IntelliHub im Air-Gapped-Intranet ohne Redis?</strong></summary>
Ja. Die Plattform läuft sofort als Single-Port-Deployment (<code>8080</code>) mit MySQL 8.0 per Docker Compose oder Fat JAR – ohne externe Internetabhängigkeit.
</details>

<details>
<summary><strong>Q4. Werden die offizielle MCP Registry API und Enterprise-SIEM unterstützt?</strong></summary>
Ja. IntelliHub stellt <code>GET /v1/servers</code> (<code>mcp-registry/v0.1</code>-kompatibel) bereit und streamt Audit-Events in Echtzeit per Webhook JSON, Splunk HEC, OTLP HTTP oder Syslog HTTP.
</details>

## Architektur & Schnellstart

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/architecture.svg" alt="IntelliHub Architecture" width="100%" />
  </a>
</p>

```bash
# Docker Compose (Standalone / 2-Replica HA) & Kubernetes Helm
git clone https://github.com/yuyang-lion/IntelliHub.git
cd IntelliHub
cp .env.example .env   # DB-Passwort und Zufallsschlüssel setzen
docker compose up -d --build
# 2-Replica HA + Redis + Nginx: docker compose -f docker-compose.ha.yml up -d --build
# Kubernetes Helm: helm upgrade --install intellihub ./deploy/helm/intellihub -n intellihub --create-namespace
```

```bash
# Lokaler Single-Port-Start
cp .env.example .env
./scripts/build-and-start.sh
```

## Kontakt

Für Fragen zum Enterprise-Einsatz, Architektur-Austausch oder Kooperationen erreichen Sie uns unter:

- **E-Mail**: [bjauto@gmail.com](mailto:bjauto@gmail.com)
- **Issues & Feedback**: [GitHub Issues](https://github.com/yuyang-lion/IntelliHub/issues)

## Lizenz

Dieses Projekt steht unter der **[GNU Affero General Public License v3.0 (AGPLv3)](./LICENSE)**.
