<div align="center">

<img src="./docs/assets/logo.svg" width="88" height="88" alt="IntelliHub Logo" />

# IntelliHub · 智枢

**Корпоративная платформа управления MCP и навыками (Enterprise MCP & Skill Platform)**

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

**IntelliHub (智枢)** — корпоративная платформа единого реестра, Zero-Trust шлюза, защиты от SSRF, оркестрации согласований BPMN 2.0 и дистрибуции **MCP (Model Context Protocol)** и **AI Skill (`SKILL.md`)**. Построена на Vue 3, Spring Boot 3, MyBatis-Plus, MySQL 8.0 (33 таблицы) и `bpmn-js` с поставкой на одном порту (`8080`).

## Ключевые возможности (v4.2)

- **Zero-Trust MCP Шлюз и двухуровневые ключи**: Streamable HTTP / SSE и JSON-RPC 2.0, корпоративные ключи приложений (`app_live_*`), персональные PAT (`ih_pat_*`), 24-часовая ротация и жёсткая проверка `PUBLISHED && LISTED`.
- **Корпоративный OIDC PKCE SSO и усиленная аутентификация**: стандартный **OIDC Authorization Code + PKCE (S256) + JWKS RS256**, маппинг атрибутов (`attrMapping`) и автосоздание пользователей (`ssoAutoProvision`); в prod-режиме (`APP_DEMO_MODE=false`) блокировка симуляций, блокировка по БД при ошибках пароля (**HTTP 423**), динамический `sessionTtlHours`, миграция паролей (`APP_INIT_PASSWORD`) и кросс-вкладочная синхронизация 401.
- **Сетевая безопасность и защита от SSRF**: движок `OutboundUrlGuard` с 4 нерушимыми правилами SSRF, режимы Default-Safe / Allowlist-Only, блокировка или аудит (Dry-Run), симулятор URL, реестр доменов/HTTPS-сертификатов и сетевые заявки через BPMN 2.0.
- **No-Code API-в-MCP и единый центр версий**: импорт OpenAPI / ручных HTTP / шлюзовых API с шифрованием учётных данных AES-256 и реальным прокси `/mcp/v1/{mcpCode}`; единое управление версиями MCP и Skill с переключением через BPMN и откатом в 1 клик.
- **Динамический RBAC, SoD, аудит и 6 языков**: меню прав из БД (`iam_permission_menu`), дерево подразделений с проверкой SoD, пагинация/закрепление столбцов во всех таблицах, `sys_audit_log` с Diff, 6 языков (`APP_DEFAULT_LOCALE=auto`), **50 Unit + 16 E2E** тестов.

## Быстрый старт

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/hero-banner.png" alt="IntelliHub v4.2 Architecture" width="100%" />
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
