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

**智枢（IntelliHub）**是面向企业的 **MCP（Model Context Protocol）+ AI Skill** 统一注册、零信任网关鉴权、两层 BPMN 2.0 审批治理、全栈审计与双引擎调试平台（Vue 3 + Spring Boot 3 + MyBatis-Plus + MySQL 8.0 28 表 + bpmn-js），采用单端口（`8080`）与 6 国语言自动探测架构，开箱即用。

## 核心亮点（v4.0）

- **零信任 MCP 网关 & 上架硬锁**：Streamable HTTP / SSE + JSON-RPC 2.0，OAuth 2.1 + OBO 隔离、24h 双活密钥轮换，全栈强锁仅 `PUBLISHED && LISTED` 可曝光与调用。
- **动态分类与双向资产治理**：`C01` 应用↔MCP 双向统计抽屉、`C02`/`C08` 动态分类目录（`sys_category`）及 `P01` 按应用筛选，联动 `SKILL.md` 一键安装。
- **2 层审批流治理 & 统一流程中心**：`C07` 收敛为 `分类红线 > 机构特例 > 平台全局` 并内置路由模拟器；原 `C04` 并入 `P06` 流程中心（含 4 步网关探测与 SoD 防自审）。
- **全栈审计与 IAM 真实组织治理**：`C06` 3-Tab 防篡改审计中心（`sys_audit_log` + 递归脱敏 + Before/After Diff 抽屉 + CSV/JSON 导出）；`I01`/`I02` 数据库实时聚合组织人数与跨组织关联。
- **6 语言自动探测 & 单端口交付**：支持 OS/浏览器/服务端 `APP_DEFAULT_LOCALE=auto` 自动语言协商，CI 覆盖 22 项单测、12 套件 E2E 与全栈 6 语言门禁。

## 全栈系统架构图

> 💡 **在线动态交互架构图**：支持点击 27 个真实源码节点查看路由/表结构，并支持 6 条核心链路（含 C06 全栈审计 Diff、C07→P06 2 层审批探测、6 语言自动探测与 CI/CD 链路）动画演示 → **[打开动态架构图](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html)**

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/hero-banner.png" alt="IntelliHub 智枢 v4.0 全栈系统架构图" width="100%" />
  </a>
</p>

## 核心文档与交互资产（v4.0）

| 文档 / 资产 | 说明 | 入口 |
| :--- | :--- | :--- |
| **官方网站（6 国语言）** | GitHub Pages 托管产品官网 | <https://yuyang-lion.github.io/IntelliHub/> |
| **动态交互架构图** | 27 节点源码/表结构探查 + 6 条核心链路单步动画 | [在线体验](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [矢量图](./docs/assets/architecture.svg) |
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
