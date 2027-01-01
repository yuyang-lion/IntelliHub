<div align="center">

<img src="./docs/assets/logo.svg" width="88" height="88" alt="IntelliHub Logo" />

# IntelliHub · 智枢

**エンタープライズ MCP・AI Skill & CLI 統合管理プラットフォーム**

[简体中文](./README.md) | [English](./README.en.md) | [Русский](./README.ru.md) | **日本語** | [한국어](./README.ko.md) | [Deutsch](./README.de.md)

[公式サイト](https://yuyang-lion.github.io/IntelliHub/) · [動的アーキテクチャ図](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [利用マニュアル](./docs/intellihub_user_manual.md) · [リリース履歴 (Releases)](https://github.com/yuyang-lion/IntelliHub/releases)

[![CI](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml/badge.svg)](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/yuyang-lion/IntelliHub?color=2563eb)](https://github.com/yuyang-lion/IntelliHub/releases)
[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](./LICENSE)
[![Vue 3](https://img.shields.io/badge/Frontend-Vue_3_+_Vite_6-42b883.svg)](./frontend-vue)
[![Spring Boot 3](https://img.shields.io/badge/Backend-Spring_Boot_3_+_Java_17-6db33f.svg)](./backend-java)
[![MySQL 8.0](https://img.shields.io/badge/Database-MySQL_8.0-4479a1.svg)](./backend-java/src/main/resources/sql/schema.sql)
[![Docker](https://img.shields.io/badge/Deploy-Docker_Compose-2496ed.svg)](./docker-compose.yml)

</div>

---

**IntelliHub（智枢）**は、エンタープライズ向けの **AI 能力統合ガバナンス＆ゼロトラスト・ゲートウェイ基盤** です。社内に分散する **MCP（Model Context Protocol）サーバー、仮想統合 MCP（vMCP ロールバンドル）、AI Skill（`SKILL.md`）、エンタープライズ CLI** を「登録・承認・ゼロトラスト実行・ランタイム保護・フルチェーン可観測性」まで一元管理します。Vue 3、Spring Boot 3、Java 17、MyBatis-Plus、MySQL 8.0、`bpmn-js` で構築され、単一ポート（`8080`）と 6 言語自動判定ですぐに稼働します。

> 📌 各バージョンの新機能や変更履歴は **[GitHub Releases](https://github.com/yuyang-lion/IntelliHub/releases)** をご覧ください。

## プラットフォームの主な機能

- **4 位一体 AI 能力マーケット & ゲートウェイ**：Remote（Streamable HTTP / SSE）および Local MCP の統合管理と JSON-RPC 2.0 ゲートウェイ、ロール別 **仮想統合 MCP（vMCP）& 動的ツール発見**（2 メタツールのみで Token 65%+ 削減）、`SKILL.md` 準拠の **AI Skill 広場 & カスタマイズ可能なターゲットクライアント管理**、さらに自社/商用/OSS 混在の **エンタープライズ CLI 管理**（ローカル `ih` ゼロディスク認証＆非同期 HITL ＋ クラウド実サンドボックス `SUBPROCESS`/`DOCKER`、4 段階サブコマンド制御、PAT 更新サービス、Skill/MCP 変換）を提供。
- **既存システム連携 & エコシステム互換**：OpenAPI 取り込みによる既存 REST API ノーコード MCP 化、**Nacos サービス / OpenAPI 双方向同期**（Spring Cloud / Dubbo 取得→承認付き MCP 化、公開済み資産の Nacos AI Registry 逆登録）、公式準拠 **MCP Registry API（`GET /v1/servers`）**、MCP / Skill / CLI 共通のマルチバージョン切替・ロールバックワークベンチを搭載。
- **ゼロトラスト認証 & OWASP ランタイム保護**：アプリ API Key（`app_live_*`）と個人 PAT（`ih_pat_*`）の 24 時間デュアルアクティブ更新、**防 Rug-Pull 契約 SHA-256 ベースライン＆自動遮断**（vMCP 内では異常ソースのみ局所隔離）、**応答 PII・秘密鍵レッドラインのリアルタイムマスキング**、および API/Nacos/CLI/SIEM を同時保護する 4 基準線 **SSRF 外部接続ファイアウォール（`OutboundUrlGuard`）** を実装。
- **企業 IAM・OIDC PKCE SSO・BPMN 2.0 承認**：多階層組織、DB 駆動の動的 RBAC と `dataScope` 隔離、職務分掌（SoD）、標準 OIDC PKCE (S256) + JWKS RS256、DB 423 ロックアウト、および `bpmn-js` 可視化ワークフロー設計と統合プロセスセンター（MCP / Skill / CLI / vMCP / ネットワーク申請）を提供。
- **フルチェーン可観測性・健全性診断・SIEM 監査**：6 タブ改ざん防止監査センター（MCP / CLI / 操作 Diff / セキュリティ / SIEM / **フルチェーン Trace ウォーターフォール**）、P95/P99 低速ツール＆部門リスク分析、0→100 透明 3 次元健全性診断カードとポリシー可視化トポロジ、および 4 プロトコル対応 **SIEM リアルタイム配信**（有界キュー・再試行付き）。
- **AI デュアルエンジン実験場 & 6 言語配信**：Skill + MCP 同時マウントと高危 HITL 確認、全画面 6 言語対応、全テーブル共通ページネーション・列固定、単一ポート Fat JAR / Docker Compose 配信。

## アーキテクチャ & クイックスタート

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/architecture.svg" alt="IntelliHub Architecture" width="100%" />
  </a>
</p>

```bash
# Docker Compose（推奨）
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
