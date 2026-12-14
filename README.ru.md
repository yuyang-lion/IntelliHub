<div align="center">

<img src="./docs/assets/logo.svg" width="88" height="88" alt="IntelliHub Logo" />

# IntelliHub · 智枢

**Корпоративная платформа управления MCP и навыками (Enterprise MCP & Skill Platform)**

[简体中文](./README.md) | [English](./README.en.md) | **Русский** | [日本語](./README.ja.md) | [한국어](./README.ko.md) | [Deutsch](./README.de.md)

[Веб-сайт](https://yuyang-lion.github.io/IntelliHub/) · [Интерактивная архитектура](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [Руководство](./docs/intellihub_user_manual.md)

[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](./LICENSE)
[![Vue 3](https://img.shields.io/badge/Frontend-Vue_3_+_Vite_6-42b883.svg)](./frontend-vue)
[![Spring Boot 3](https://img.shields.io/badge/Backend-Spring_Boot_3_+_Java_17-6db33f.svg)](./backend-java)
[![MySQL 8.0](https://img.shields.io/badge/Database-MySQL_8.0-4479a1.svg)](./backend-java/src/main/resources/sql/schema.sql)
[![Docker](https://img.shields.io/badge/Deploy-Docker_Compose-2496ed.svg)](./docker-compose.yml)

</div>

---

**IntelliHub (智枢)** — корпоративная платформа единого реестра, Zero-Trust шлюза, оркестрации согласований BPMN 2.0 и дистрибуции **MCP (Model Context Protocol)** и **AI Skill (`SKILL.md`)**. Построена на Vue 3, Spring Boot 3, MyBatis-Plus, MySQL 8.0 и `bpmn-js` с поставкой на одном порту (`8080`).

## Ключевые возможности

- **Zero-Trust MCP Шлюз**: Streamable HTTP / SSE и JSON-RPC 2.0, изоляция OAuth 2.1 + OBO, фильтрация инструментов (Context Narrowing), DLP-маскирование и **24-часовая ротация ключей без простоя**.
- **Каталог Skill (`SKILL.md`)**: просмотр дерева файлов, сканирование Prompt-инъекций и AST-скриптов, установка в 1 клик (**CLI / IDE JSON / Git / Zip**) для Cursor, Claude Code, Antigravity и Dify.
- **BPMN 2.0 и Центр процессов**: визуальный дизайнер `bpmn-js`, центр задач и делегирования (`P06`), контроль разделения обязанностей (SoD) и автоматическая публикация.
- **AI Полигон + HITL**: совместный запуск до 3 Skills и 5 Remote MCP с LLM-провайдерами (ключи зашифрованы AES-256) и ручным подтверждением опасных действий (Human-in-the-Loop).
- **Корпоративный IAM и аудит**: строгая JWT Bearer авторизация, мгновенный отзыв сессий при блокировке, трассировка по TraceID/MessageID и экспорт в CSV.

## Быстрый старт

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/hero-banner.png" alt="IntelliHub v4.0 Architecture" width="100%" />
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
