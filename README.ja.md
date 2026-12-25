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

- **ゼロトラスト MCP ゲートウェイ & 公開ハードロック**：Streamable HTTP / SSE・JSON-RPC 2.0、OAuth 2.1 + OBO 分離、**24時間デュアルアクティブ鍵ローテーション**、`PUBLISHED && LISTED` 厳格制御を標準搭載。
- **動的カテゴリ & Skill 段階的配布（`SKILL.md`）**：`sys_category` 動的管理、`C01` アプリ↔MCP 双方向可視化、AST スキャン、**CLI / IDE JSON / Git / Zip** ワンクリック導入。
- **2層 BPMN 2.0 承認 & 統合プロセスセンター（`P06`）**：`CATEGORY > ORG > GLOBAL` ルーティングとシミュレーター（`C07`）、旧 `C04` 4段階ゲートウェイ検証を統合した `P06`、職務分掌（SoD）強制。
- **AI デュアルエンジン・プレイグラウンド + HITL**：Skill と Remote MCP を同時マウントし、AES-256 暗号化 LLM（`C09`）と連携。高リスク操作は人的確認（HITL）を強制。
- **企業 IAM & 3タブ全経路監査センター（`C06`）**：DB 実数集計の組織ツリー（`I01`/`I02`）、厳格な JWT 認証、再帰マスキング＋**Before/After Diff ドロワー**、CSV/JSON エクスポート。6言語自動検出（`APP_DEFAULT_LOCALE=auto`）、**22単体 + 12 E2E** 検証済み。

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
