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

**智枢（IntelliHub）**是面向企业的 **MCP（Model Context Protocol）+ AI Skill** 统一注册、零信任网关鉴权、出网 SSRF 安全治理、BPMN 2.0 审批编排、全栈审计与双引擎调试平台（Vue 3 + Spring Boot 3 + MyBatis-Plus + MySQL 8.0 32 表 + bpmn-js），采用单端口（`8080`）与 6 国语言自动探测架构，开箱即用。

## 核心亮点（v4.1）

- **零信任 MCP 网关 & 分层凭证体系**：原生支持 Streamable HTTP / SSE 与 JSON-RPC 2.0，提供企业应用 API Key（`app_live_*`）+ 个人访问令牌 PAT（`ih_pat_*`）双活策略、24h 密钥平滑轮换，全栈强锁仅 `PUBLISHED && LISTED` 资产可曝光与调用。
- **网络与外联安全（SSRF 防护）**：内置 `OutboundUrlGuard` 出网防 SSRF 引擎（4 项不可绕过安全底线），支持「默认安全 / 仅限名单内地址（高安全）」策略与「直接拦截 / 灰度试跑」模式、出网地址实时模拟器、平台域名与 HTTPS 证书管理及接入 BPMN 2.0 审批的网络开通申请单。
- **存量 API 零代码封装 & 统一多版本工作台**：支持 OpenAPI / 手工 HTTP / 网关同步三合一数据源与 AES-256 加密认证托管，经 BPMN 审批后由 `/mcp/v1/{mcpCode}` 真实代理转发；MCP 与 Skill 全链路提供 6 项审计元数据、多版本原子切换与历史版本一键回切。
- **动态 RBAC 权限、登录安全与组织树形选人**：数据库驱动动态菜单树（`iam_permission_menu`）并全栈打通前后端动态权限与 `dataScope` 隔离；「角色与权限」配备双栏组织树形批量选人器与结构化 SoD 引擎；「登录与安全」3-Tab（SSO 全生命周期管理、账号/网关双卡策略、防误踢在线会话管控）与 `/login` 实时联动（支持强制 SSO 与超管应急通道）。
- **全站企业级表格交互 & 全栈审计**：全站列表统一分页并内置全局表格增强器（左/右列锁定、表头列宽拖拽调整、`⚙ 列设置` 与本地记忆）；3-Tab 防篡改审计中心（`sys_audit_log` + 递归脱敏 + Before/After Diff 抽屉 + CSV/JSON 导出）。
- **6 语言自动探测 & 单端口高质量交付**：支持 OS/浏览器/服务端 `APP_DEFAULT_LOCALE=auto` 自动语言协商，CI 覆盖 **41 项 JUnit 5 单元测试**、**16 套件 E2E** 与全栈 6 语言门禁。

## 全栈系统架构图

> 💡 **在线动态交互架构图**：支持点击 27 个真实源码节点查看路由/表结构，并支持 6 条核心链路动画演示 → **[打开动态架构图](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html)**

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/hero-banner.png" alt="IntelliHub 智枢 v4.1 全栈系统架构图" width="100%" />
  </a>
</p>

## 核心文档与交互资产（v4.1）

| 文档 / 资产 | 说明 | 入口 |
| :--- | :--- | :--- |
| **官方网站（6 国语言）** | GitHub Pages 托管产品官网 | <https://yuyang-lion.github.io/IntelliHub/> |
| **动态交互架构图** | 27 节点源码/表结构探查 + 6 条核心链路单步动画（32 张 MySQL 表） | [在线体验](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [矢量图](./docs/assets/architecture.svg) |
| **产品使用手册** | 门户/管控全功能操作、IDE 接入与运维排障 | [docs/intellihub_user_manual.md](./docs/intellihub_user_manual.md) |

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
