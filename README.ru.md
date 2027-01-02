<div align="center">

<img src="./docs/assets/logo.svg" width="88" height="88" alt="IntelliHub Logo" />

# IntelliHub · 智枢

**Корпоративная платформа управления MCP, AI Skill и CLI (Enterprise MCP, Skill & CLI Governance Platform)**

[简体中文](./README.md) | [English](./README.en.md) | **Русский** | [日本語](./README.ja.md) | [한국어](./README.ko.md) | [Deutsch](./README.de.md)

[Веб-сайт](https://yuyang-lion.github.io/IntelliHub/) · [Интерактивная архитектура](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [Руководство](./docs/intellihub_user_manual.md) · [История релизов (Releases)](https://github.com/yuyang-lion/IntelliHub/releases)

[![CI](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml/badge.svg)](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/yuyang-lion/IntelliHub?color=2563eb)](https://github.com/yuyang-lion/IntelliHub/releases)
[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](./LICENSE)
[![Vue 3](https://img.shields.io/badge/Frontend-Vue_3_+_Vite_6-42b883.svg)](./frontend-vue)
[![Spring Boot 3](https://img.shields.io/badge/Backend-Spring_Boot_3_+_Java_17-6db33f.svg)](./backend-java)
[![MySQL 8.0](https://img.shields.io/badge/Database-MySQL_8.0-4479a1.svg)](./backend-java/src/main/resources/sql/schema.sql)
[![Docker](https://img.shields.io/badge/Deploy-Docker_Compose-2496ed.svg)](./docker-compose.yml)

</div>

---

**IntelliHub (智枢)** — корпоративная платформа **единого управления ИИ-инструментами и Zero-Trust шлюз**. Она объединяет **MCP-серверы (Model Context Protocol), виртуальные наборы MCP (vMCP), AI Skill (`SKILL.md`) и корпоративные CLI** в единый контур: регистрация, согласование, безопасный вызов, защита контента в Runtime и сквозная наблюдаемость. Построена на Vue 3, Spring Boot 3, Java 17, MyBatis-Plus, MySQL 8.0 и `bpmn-js` с поставкой на одном порту (`8080`) и поддержкой 6 языков.

> 📌 Подробный список изменений по версиям публикуется в **[GitHub Releases](https://github.com/yuyang-lion/IntelliHub/releases)**.

## Основные возможности платформы

- **4-доменная онлайн-оценка и реальное выполнение LIVE (`/console/c16` · Новое в v5.2)**: специализированные режимы оценки для MCP, Skill, CLI и vMCP, выбор активов платформы из списка и переход в 1 клик из 4 таблиц активов, загрузка **JSON / JSONL / CSV / YAML** с шаблонами и авто-маскированием секретов/PII, изолированные фикстуры Fixture, переключение **DRY_RUN ↔ LIVE** (опасные операции записи автоматически переводятся в безопасный DRY_RUN), Diff-матрица и шлюз согласования BPMN.
- **Единый рабочий кабинет сотрудника (`/portal/workbench` · v5.1)**: стартовая страница после входа с полной 8-пунктовой навигацией, глобальным поиском `⌘K` (автодополнение активов/заявок и переход в AI-полигон), левой панелью профиля/PAT/7-дневной статистики и настроек, карточками согласования SoD-001 с **модальным окном деталей без ухода с экрана**, 4 вкладками возможностей и рекомендациями.
- **Единый центр ИИ-возможностей (4-в-1)**: каталог и JSON-RPC 2.0 шлюз для Remote (Streamable HTTP/SSE) и Local MCP с Tool Inspector; **виртуальные MCP-наборы (vMCP) и динамический поиск инструментов** (2 мета-инструмента, экономия 65%+ токенов, Preview as User); каталог **AI Skill (`SKILL.md`) с AST-сканированием и настройкой целевых клиентов**; корпоративная **платформа управления CLI** (локальный `ih` без записи секретов на диск + асинхронный HITL, облачная песочница `SUBPROCESS`/`DOCKER`, 4-уровневые политики подкоманд, сервис обновлений PAT и конвертация CLI→Skill/MCP).
- **No-Code интеграция и совместимость экосистемы**: обёртка существующих REST API (OpenAPI) в управляемые MCP без кода; **двусторонняя синхронизация Nacos / OpenAPI** (импорт Spring Cloud / Dubbo в MCP через BPMN и обратная публикация в Nacos AI Registry); официальный **MCP Registry API (`GET /v1/servers`)** и единое управление версиями с атомарным переключением и откатом.
- **Zero-Trust безопасность и OWASP Runtime-защита**: App API Key (`app_live_*`) и PAT (`ih_pat_*`) с 24ч ротацией; **защита от Rug-Pull подмены инструментов** (фиксация SHA-256, авто-разрыв цепи и локальная изоляция в vMCP); **маскирование PII и неотключаемая красная линия для секретов** в реальном времени; **SSRF-брандмауэр (`OutboundUrlGuard`)** для API-прокси, Nacos, источников CLI, OIDC и SIEM.
- **Корпоративный IAM, OIDC PKCE SSO, BPMN 2.0 и коннекторы каналов**: многоуровневая оргструктура, динамический RBAC из БД с изоляцией `dataScope`, правила SoD, стандартный OIDC PKCE (S256) + JWKS RS256, блокировка 423 по БД, визуальный дизайнер `bpmn-js`, центр коннекторов каналов (Feishu/Slack/DingTalk/WeCom/Teams/Google Chat/свои каналы, режимы App ID+Secret и Webhook с реальной проверкой) и мобильное H5-согласование (`/m/approve/:orderNo`) на 6 языках.
- **Сквозная наблюдаемость, 3D-оценка здоровья и SIEM**: 6-вкладочный аудит (MCP / CLI / Diff / безопасность / SIEM / **сквозной Trace-водопад**), рейтинги медленных инструментов P95/P99 и риск-профиль подразделений, прозрачная 3D-оценка здоровья 0→100 с топологией политик и **SIEM-экспорт в реальном времени** по 4 протоколам.
- **Распределённый кластер HA, AI-полигон и 6 языков**: встроенный RESP2 Redis-клиент с авто-режимом (`APP_STATE_MODE=AUTO`: без Redis работает в памяти на 1 узле, с Redis — Lua QPS-лимитер, Pub/Sub инвалидация кэша/политик, атомарные блокировки HITL и пробы K8s `/health/live` & `/ready`), панель кластера HA, **Helm Chart (`deploy/helm/intellihub/`)** и 2-репликовый `docker-compose.ha.yml`; совместный AI-полигон Skill + MCP с HITL и 6 языков интерфейса и API.

## Сравнение с другими решениями

| Возможность | **IntelliHub** | Лёгкий MCP-прокси | Каталог / MCP Registry | Платформы оркестрации агентов |
| :--- | :---: | :---: | :---: | :---: |
| **Единое управление 4 типами активов** (MCP / vMCP / Skill / CLI) | **Встроено** | Только MCP | Только каталог | Фокус на ИИ-приложениях |
| **vMCP-наборы и динамический поиск инструментов (−65%+ токенов)** | **Встроено** | Частично | Нет | Ручной выбор в каждом приложении |
| **No-Code обёртка REST API и двусторонняя синхронизация Nacos** | **Встроено** | Ограниченно | Нет | Ручная настройка плагинов |
| **Управление корпоративными CLI (`ih` без секретов на диске + Sandbox)** | **Встроено** | Нет | Нет | Нет |
| **OWASP Runtime-защита (Anti-Rug-Pull / PII и секреты / SSRF)** | **Встроено** | Базовая авторизация | Нет | Базовая фильтрация |
| **BPMN 2.0, SoD, HITL, Trace-водопад и SIEM в реальном времени** | **Встроено** | Только access-логи | Нет | Трейсы диалогов |

## Часто задаваемые вопросы (FAQ)

<details>
<summary><strong>Q1. Чем IntelliHub отличается от платформ вроде Dify или Coze?</strong></summary>
Они дополняют друг друга: платформы оркестрации отвечают за логику агентов и диалоги, а IntelliHub выступает корпоративным фундаментом управления MCP, vMCP, Skill и CLI с согласованием BPMN 2.0, Zero-Trust шлюзом, защитой Runtime и аудитом SIEM.
</details>

<details>
<summary><strong>Q2. Как динамический поиск инструментов в vMCP экономит 65%+ токенов?</strong></summary>
Вместо передачи десятков схем инструментов в каждом запросе vMCP публикует всего 2 мета-инструмента (<code>discover_tools</code> и <code>invoke_tool</code>). Агент сам находит нужный инструмент по смыслу и вызывает его, не превышая лимиты IDE-клиентов.
</details>

<details>
<summary><strong>Q3. Можно ли развернуть платформу в изолированном контуре без Redis?</strong></summary>
Да. Платформа запускается на одном порту (<code>8080</code>) через Docker Compose или Fat JAR и требует только MySQL 8.0 — без внешнего интернета и обязательного Redis.
</details>

<details>
<summary><strong>Q4. Поддерживаются ли официальный MCP Registry API и корпоративные SIEM?</strong></summary>
Да. Доступен стандартный <code>GET /v1/servers</code> (совместим с <code>mcp-registry/v0.1</code>) и экспорт событий в реальном времени по Webhook JSON, Splunk HEC, OTLP HTTP и Syslog HTTP.
</details>

## Архитектура и быстрый старт

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/architecture.svg" alt="IntelliHub Architecture" width="100%" />
  </a>
</p>

```bash
# Docker Compose (Standalone / 2-Replica HA) & Kubernetes Helm
git clone https://github.com/yuyang-lion/IntelliHub.git
cd IntelliHub
cp .env.example .env   # Задайте пароль БД и случайные ключи
docker compose up -d --build
# 2-репликовый HA + Redis + Nginx: docker compose -f docker-compose.ha.yml up -d --build
# Kubernetes Helm: helm upgrade --install intellihub ./deploy/helm/intellihub -n intellihub --create-namespace
```

```bash
# Локальный запуск (один порт 8080)
cp .env.example .env
./scripts/build-and-start.sh
```

## Контакты

По вопросам корпоративного внедрения, архитектуры и сотрудничества свяжитесь с нами:

- **Email**: [bjauto@gmail.com](mailto:bjauto@gmail.com)
- **Вопросы и предложения**: [GitHub Issues](https://github.com/yuyang-lion/IntelliHub/issues)

## Лицензия

Проект распространяется под лицензией **[GNU Affero General Public License v3.0 (AGPLv3)](./LICENSE)**.
