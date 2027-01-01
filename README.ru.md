<div align="center">

<img src="./docs/assets/logo.svg" width="88" height="88" alt="IntelliHub Logo" />

# IntelliHub · 智枢

**Корпоративная платформа управления MCP, AI Skill и CLI (Enterprise MCP, Skill & CLI Platform)**

[简体中文](./README.md) | [English](./README.en.md) | **Русский** | [日本語](./README.ja.md) | [한국어](./README.ko.md) | [Deutsch](./README.de.md)

[Веб-сайт](https://yuyang-lion.github.io/IntelliHub/) · [Интерактивная архитектура](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [Руководство](./docs/intellihub_user_manual.md)

[![CI](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml/badge.svg)](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml)
[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](./LICENSE)
[![Vue 3](https://img.shields.io/badge/Frontend-Vue_3_+_Vite_6-42b883.svg)](./frontend-vue)
[![Spring Boot 3](https://img.shields.io/badge/Backend-Spring_Boot_3_+_Java_17-6db33f.svg)](./backend-java)
[![MySQL 8.0](https://img.shields.io/badge/Database-MySQL_8.0-4479a1.svg)](./backend-java/src/main/resources/sql/schema.sql)
[![Docker](https://img.shields.io/badge/Deploy-Docker_Compose-2496ed.svg)](./docker-compose.yml)

</div>

---

**IntelliHub (智枢)** — корпоративная платформа единого реестра, Zero-Trust шлюза, **сквозной трассировки Trace-водопада**, **двусторонней синхронизации Nacos / OpenAPI**, **OWASP MCP защиты контента**, **SIEM-экспорта и 3D-оценки здоровья** для **MCP (Model Context Protocol)**, **виртуальных MCP-наборов (vMCP)**, **AI Skill (`SKILL.md`)** и **корпоративных CLI**. Построена на Vue 3, Spring Boot 3, MyBatis-Plus, MySQL 8.0 (**47 таблиц**) и `bpmn-js` с поставкой на одном порту (`8080`).

## Ключевые возможности (v4.8)

- **Сквозная трассировка Trace-водопад и профиль рисков/задержек (новое в v4.8)**: автоматический сбор Span (`trace_span` #47) по всей цепочке vMCP / MCP / проверка контрактов / SSRF / API-прокси / CLI-песочница / маскирование PII с обязательным удалением секретов до записи в БД. 6-я вкладка аудита включает Гант-водопад (переход в 1 клик), топ медленных инструментов P95/P99 и риск-профиль по подразделениям.

- **Двусторонняя синхронизация Nacos / OpenAPI (новое в v4.7)**: нативно встроена в движок No-Code API-в-MCP. Управляет кластерами Nacos, пространствами имён и учётными данными (шифрование AES-256 + проверка SSRF `OutboundUrlGuard`), автоматически импортирует микросервисы Spring Cloud / Dubbo с документацией OpenAPI и в 1 клик создаёт контролируемые MCP (`API_WRAPPER` + обязательное согласование BPMN 2.0 `MNC*`). В обратном направлении публикует утверждённые (`PUBLISHED & LISTED`, без блокировки Rug-Pull) MCP и Skill в Nacos AI Registry (`nacos-ai-registry/v1`) с JSON-предпросмотром и аудитом.

- **SIEM-экспорт в реальном времени + Прозрачная 3D-оценка здоровья + Официальный MCP Registry API (новое в v4.6)**: ① **SIEM-экспорт (5-я вкладка аудита)**: асинхронная отправка по `WEBHOOK_JSON`, `SPLUNK_HEC`, `OTLP_HTTP` и `SYSLOG_HTTP` с шифрованием токенов AES-256, обязательной проверкой `OutboundUrlGuard` (SSRF) и тестовой диагностикой; ② **Прозрачная оценка 0→100 и отчёт о проверке**: полная детализация `checks` (безопасность/надёжность/сопровождение, блокировки guardrails не снижают надёжность) и **100% реальные 7-дневные тренды из БД** в компактных значках каталогов и раскрываемой карточке MCP / Skill / CLI; ③ **Официальный MCP Registry API**: `GET /v1/servers` и `/v1/servers/{namespace}/{name}` (`mcp-registry/v0.1`) с автофильтрацией заблокированных сервисов.

- **OWASP MCP защита контента и контрактов в Runtime (новое в v4.5)**: защита от Rug-Pull подмены инструментов (фиксация SHA-256 базы, детекция Prompt Injection, авто-разрыв цепи `403 CONTRACT_DRIFT_BLOCKED`, **локальная изоляция** в vMCP без остановки исправных инструментов, построчный Diff и BPMN-пересогласование) + **маскирование PII и секретов в ответах** (неотключаемая красная линия для ключей/токенов, защита от ReDoS и интерактивный симулятор).

- **Виртуальные наборы MCP (vMCP / Role Bundles) и динамический поиск инструментов (новое в v4.4)**: объединение отобранных инструментов из MCP, API-прокси и CLI-обёрток в **1 точку входа (`/mcp/bundle/{code}`)** для каждой роли с автообновлением клиентов, режимом **Dynamic Tool Search** (всего 2 мета-инструмента вместо >80, экономия 65%+ токенов), функцией **Preview as User** + топологией политик, защитой от дублирования и BPMN-согласованием.

- **Корпоративная платформа управления CLI (новое в v4.3)**: единое управление внутренними, коммерческими и Open-Source CLI; 4-режимная динамическая форма создания (источник × дистрибуция × режим + загрузка реальных бинарных артефактов с SHA-256), **обязательное согласование BPMN 2.0**, версионирование с откатом/отзывом и **сервис обновлений CLI** (`Bearer ih_pat_*`); двухрежимное выполнение (локальный `ih` без записи секретов на диск + подключаемая облачная песочница `CliSandboxExecutor` `AUTO | SUBPROCESS | DOCKER` с маскированием секретов), 4-уровневые политики подкоманд, **генерация Skill и обёртка в MCP (`CLI_WRAPPER` шлюзовой мост)** и проверка источников через `OutboundUrlGuard`.
- **Управление целевыми клиентами (новое в v4.3)**: встроенные (`Cursor`, `WorkBuddy`, `Claude Code`, `Antigravity`, `Dify`) и пользовательские клиенты с шаблонами каталогов и команд, синхронизируемыми с каталогами Skill и CLI.
- **Zero-Trust MCP Шлюз и OIDC PKCE SSO**: Streamable HTTP / SSE и JSON-RPC 2.0, ключи приложений (`app_live_*`), PAT (`ih_pat_*`), стандартный OIDC PKCE (S256) + JWKS RS256, блокировка по БД (HTTP 423) и синхронизация 401 между вкладками.
- **Защита от SSRF, No-Code API-в-MCP и 6-Tab аудит**: `OutboundUrlGuard` (защита API-прокси, источников CLI, SIEM и серверов Nacos), динамический RBAC, пагинация/закрепление столбцов во всех таблицах, 6-вкладочный аудит (MCP / CLI / Diff / безопасность / SIEM / Trace-водопад), **93 Unit + 24 E2E тестов + 6 языков (682×5)**.

## Быстрый старт

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/architecture.svg" alt="IntelliHub v4.8 Architecture" width="100%" />
  </a>
</p>

```bash
# Docker Compose
git clone https://github.com/yuyang-lion/IntelliHub.git
cd IntelliHub
cp .env.example .env   # Задайте пароль БД и случайные ключи
docker compose up -d --build
# Откройте http://127.0.0.1:8080
```

```bash
# Локальный запуск (один порт 8080)
cp .env.example .env
./scripts/build-and-start.sh
```

## Лицензия

Проект распространяется под лицензией **[GNU Affero General Public License v3.0 (AGPLv3)](./LICENSE)**.
