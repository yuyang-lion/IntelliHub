<div align="center">

<img src="./docs/assets/logo.svg" width="88" height="88" alt="IntelliHub 智枢 Logo" />

# IntelliHub · 智枢

**企业级 MCP 与技能管理平台（Enterprise MCP & Skill Management Platform）**

**简体中文** | [English](./README.en.md) | [Русский](./README.ru.md) | [日本語](./README.ja.md) | [한국어](./README.ko.md) | [Deutsch](./README.de.md)

[官方网站](https://yuyang-lion.github.io/IntelliHub/) · [动态交互架构图](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [产品使用手册](./docs/intellihub_user_manual.md)

[![CI](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml/badge.svg)](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml)
[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](./LICENSE)
[![Vue 3](https://img.shields.io/badge/Frontend-Vue_3_+_Vite_6-42b883.svg)](./frontend-vue)
[![Spring Boot 3](https://img.shields.io/badge/Backend-Spring_Boot_3_+_Java_17-6db33f.svg)](./backend-java)
[![MySQL 8.0](https://img.shields.io/badge/Database-MySQL_8.0-4479a1.svg)](./backend-java/src/main/resources/sql/schema.sql)
[![Docker](https://img.shields.io/badge/Deploy-Docker_Compose-2496ed.svg)](./docker-compose.yml)

</div>

---

**智枢（IntelliHub）**是面向企业的 **MCP（Model Context Protocol）+ AI Skill** 统一注册、零信任网关鉴权、BPMN 2.0 审批编排与双引擎调试平台（Vue 3 + Spring Boot 3 + MyBatis-Plus + MySQL 8.0 + bpmn-js），采用单端口（`8080`）生产架构，开箱即用。

## 全栈系统架构图

> 💡 **在线动态交互架构图**：支持点击 25 个真实源码节点查看路由/表结构，并支持 5 条核心链路（含 6 国语言全栈 i18n 与 CI/CD 交付链路）动画演示 → **[打开动态架构图](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html)**

```mermaid
flowchart TB
    subgraph Clients["01 · 接入端与外部生态"]
        BROWSER["🌐 企业 Web 浏览器<br/>门户 / 管控台 / 流程中心"]
        IDE["💻 AI IDE & Agent<br/>Cursor / Claude Code / Antigravity"]
        SSO["🔐 企业 4A / SSO<br/>OIDC / 短信 OTP / 账密"]
        UPSTREAM["☁️ 上游 MCP / LLM / Webhook<br/>业务 API · 多模型供应商 · 通知"]
    end

    subgraph Frontend["02 · 前端呈现层 (Vue 3 + Vite 6 + bpmn-js)"]
        PORTAL["🏪 门户广场 (P01–P05)"]
        SKILLS["🧩 Skill 广场 (S01–S02)"]
        PG["🤖 AI 实验场 (P04 · HITL)"]
        PC["📋 流程中心 (P06)"]
        CONSOLE["⚙️ 管控中心 (I01–I04, C01–C09)"]
    end

    subgraph Gateway["03 · 统一接入与零信任安全层 (Spring Boot 3 :8080)"]
        SPA["🧭 SpaForwardController<br/>no-store 禁缓存"]
        AUTH["🔒 AuthSessionFilter<br/>严格 JWT Bearer"]
        I18N["🗣️ I18nResponseBodyAdvice<br/>6 国语言自动本地化"]
        MCPGW["⚡ MCP Streamable HTTP 网关<br/>/mcp/v1/{code} · OBO · 双活密钥"]
    end

    subgraph Services["04 · 业务控制器与核心引擎层 (Java 17)"]
        CTRL["📦 8 大 REST Controllers"]
        BPMN["🔄 BpmnWorkflowEngine<br/>BPMN 2.0 · SoD · 自动上架"]
        SEC["🗝 CryptoService & Notification<br/>AES-256 · JWT · Webhook"]
    end

    subgraph Storage["05 · 持久化存储 (MySQL 8.0 · 26 张表)"]
        DB_IAM[("🗄 IAM 身份域 (9)")]
        DB_MCP[("🗄 MCP 治理域 (7)")]
        DB_SKILL[("🗄 Skill & 模型域 (4)")]
        DB_WF[("🗄 流程 & 通知域 (6)")]
    end

    BROWSER --> SPA & AUTH
    IDE --> MCPGW
    SSO --> AUTH
    SPA --> PORTAL
    PORTAL & SKILLS & PG & PC & CONSOLE --> AUTH
    AUTH --> CTRL
    MCPGW --> SEC & DB_MCP & UPSTREAM
    CTRL --> BPMN & SEC & DB_IAM & DB_MCP & DB_SKILL
    BPMN --> DB_WF & SEC
    SEC --> UPSTREAM
```

## 核心文档与交互资产（v4.0）

| 文档 / 资产 | 说明 | 入口 |
| :--- | :--- | :--- |
| **官方网站（6 国语言）** | GitHub Pages 托管产品官网 | <https://yuyang-lion.github.io/IntelliHub/> |
| **动态交互架构图** | 25 节点源码/表结构探查 + 5 条核心链路单步动画 | [在线体验](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [源文件](./docs/architecture/intellihub_architecture.html) |
| **产品使用手册 (v4.0)** | 门户/管控全功能操作、IDE 接入与运维排障 | [docs/intellihub_user_manual.md](./docs/intellihub_user_manual.md) |

## 快速启动

### Docker Compose 一键部署
```bash
git clone https://github.com/yuyang-lion/IntelliHub.git
cd IntelliHub
cp .env.example .env   # 请修改其中的数据库密码与安全密钥
docker compose up -d --build
# 访问 http://127.0.0.1:8080
```

### 本地单端口一键构建启动
```bash
cp .env.example .env
./scripts/build-and-start.sh
# 访问 http://127.0.0.1:8080
```

## MCP Streamable HTTP 网关调用示例
```bash
curl -X POST http://127.0.0.1:8080/mcp/v1/M0060100021 \
  -H "Authorization: Bearer mcp_live_7e3a91c4b2f08d61a9e2c118" \
  -H "Content-Type: application/json" \
  -d '{"jsonrpc":"2.0","id":1,"method":"tools/list"}'
```

## 开源协议（License）

本项目采用 **[GNU Affero General Public License v3.0（AGPLv3）](./LICENSE)** 开源协议发布。
