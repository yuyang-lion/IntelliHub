<div align="center">

<img src="./docs/assets/logo.svg" width="88" height="88" alt="IntelliHub Logo" />

# IntelliHub · 智枢

**エンタープライズ MCP & スキル管理プラットフォーム**

[简体中文](./README.md) | [English](./README.en.md) | [Русский](./README.ru.md) | **日本語** | [한국어](./README.ko.md) | [Deutsch](./README.de.md)

[公式サイト](https://yuyang-lion.github.io/IntelliHub/) · [動的アーキテクチャ図](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [利用マニュアル](./docs/intellihub_user_manual.md)

[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](./LICENSE)
[![Vue 3](https://img.shields.io/badge/Frontend-Vue_3_+_Vite_6-42b883.svg)](./frontend-vue)
[![Spring Boot 3](https://img.shields.io/badge/Backend-Spring_Boot_3_+_Java_17-6db33f.svg)](./backend-java)
[![MySQL 8.0](https://img.shields.io/badge/Database-MySQL_8.0-4479a1.svg)](./backend-java/src/main/resources/sql/schema.sql)
[![Docker](https://img.shields.io/badge/Deploy-Docker_Compose-2496ed.svg)](./docker-compose.yml)

</div>

---

**IntelliHub（智枢）**は、企業向けの **MCP（Model Context Protocol）** ツールおよび **AI Skill（`SKILL.md`）** を統合管理するゼロトラスト・ガバナンス基盤です。Vue 3、Spring Boot 3、MyBatis-Plus、MySQL 8.0、`bpmn-js` で構築され、単一ポート（`8080`）ですぐに稼働します。

## 主な機能

- **ゼロトラスト MCP ゲートウェイ**：Streamable HTTP / SSE・JSON-RPC 2.0 対応。OAuth 2.1 + OBO 分離、ツールホワイトリスト（Context Narrowing）、DLP 脱敏、**24時間デュアルアクティブ鍵ローテーション**を標準搭載。
- **Skill 段階的配布（`SKILL.md`）**：複数ファイル構成のディレクトリ閲覧、プロンプト注入・AST スキャン、Cursor / Claude Code / Antigravity / Dify 向け **CLI / IDE JSON / Git / Zip** ワンクリック導入。
- **BPMN 2.0 承認とワークフローセンター**：`bpmn-js` 可視化デザイナー、統合承認インボックス・代理承認（`P06`）、職務分掌（SoD）チェック、最終承認後の自動公開。
- **AI デュアルエンジン・プレイグラウンド + HITL**：Skill と Remote MCP を同時マウントし、AES-256 暗号化 LLM プロバイダー（`C09`）と連携。高リスク操作は人的確認（Human-in-the-Loop）を強制。
- **企業 IAM と全経路監査**：厳格な JWT Bearer 認証、アカウント凍結時の即時セッション失効、TraceID / MessageID 追跡および CSV エクスポート。

## クイックスタート

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/hero-banner.png" alt="IntelliHub v4.0 Architecture" width="100%" />
  </a>
</p>

```bash
# Docker Compose
git clone https://github.com/yuyang-lion/IntelliHub.git
cd IntelliHub
cp .env.example .env   # DB パスワードと安全なランダム鍵を設定
docker compose up -d --build
# http://127.0.0.1:8080 にアクセス
```

```bash
# ローカル単一ポート起動
cp .env.example .env
./scripts/build-and-start.sh
```

## ライセンス

本プロジェクトは **[GNU Affero General Public License v3.0 (AGPLv3)](./LICENSE)** の下で公開されています。
