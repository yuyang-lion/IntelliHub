<div align="center">

<img src="./docs/assets/logo.svg" width="88" height="88" alt="IntelliHub Logo" />

# IntelliHub · 智枢

**エンタープライズ MCP & スキル管理プラットフォーム**

[简体中文](./README.md) | [English](./README.en.md) | [Русский](./README.ru.md) | **日本語** | [한국어](./README.ko.md) | [Deutsch](./README.de.md)

[公式サイト](https://yuyang-lion.github.io/IntelliHub/) · [動的アーキテクチャ図](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [利用マニュアル](./docs/intellihub_user_manual.md)

[![CI](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml/badge.svg)](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml)
[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](./LICENSE)
[![Vue 3](https://img.shields.io/badge/Frontend-Vue_3_+_Vite_6-42b883.svg)](./frontend-vue)
[![Spring Boot 3](https://img.shields.io/badge/Backend-Spring_Boot_3_+_Java_17-6db33f.svg)](./backend-java)
[![MySQL 8.0](https://img.shields.io/badge/Database-MySQL_8.0-4479a1.svg)](./backend-java/src/main/resources/sql/schema.sql)
[![Docker](https://img.shields.io/badge/Deploy-Docker_Compose-2496ed.svg)](./docker-compose.yml)

</div>

---

**IntelliHub（智枢）**は、企業向けの **MCP（Model Context Protocol）** ツールおよび **AI Skill（`SKILL.md`）** を統合管理するゼロトラスト・ガバナンス基盤です。Vue 3、Spring Boot 3、MyBatis-Plus、MySQL 8.0（33テーブル）、`bpmn-js` で構築され、単一ポート（`8080`）ですぐに稼働します。

## 主な機能（v4.2）

- **ゼロトラスト MCP ゲートウェイ & 階層型クレデンシャル**：Streamable HTTP / SSE・JSON-RPC 2.0、アプリ API Key（`app_live_*`）＋個人 PAT（`ih_pat_*`）の二層認証、24時間鍵ローテーション、`PUBLISHED && LISTED` 厳格制御を標準搭載。
- **エンタープライズ OIDC PKCE SSO & 本番認証強化**：標準 **OIDC Authorization Code + PKCE (S256) + JWKS RS256** 署名検証、`attrMapping`・`ssoAutoProvision` 自動プロビジョニングに対応。本番モード（`APP_DEMO_MODE=false`）では模擬ログインを遮断し、DB 共有アカウントロック（**HTTP 423**）、動的セッション有効期限（`sessionTtlHours`）、初期パスワード移行（`APP_INIT_PASSWORD`）、マルチタブ 401 同期回収を実装。
- **ネットワーク & 外部接続セキュリティ（SSRF 対策）**：`OutboundUrlGuard` による4つの必須ベースライン、安全デフォルト／許可リスト限定モード、即時遮断／ドライラン切替、URL 疎通シミュレーター、ドメイン・HTTPS 証明書管理、BPMN 2.0 承認付きネットワーク開通申請を提供。
- **既存 API ノーコード MCP 化 & 統合マルチバージョン管理**：OpenAPI／手動 HTTP／ゲートウェイ同期を AES-256 暗号化認証付きで `/mcp/v1/{mcpCode}` へ実プロキシ変換。MCP・Skill 共通の監査メタデータ、BPMN 承認切替、ワンクリック・ロールバックに対応。
- **動的 RBAC・3タブ監査 & 6言語自動検出**：DB 駆動権限メニュー（`iam_permission_menu`）、2ペイン組織ツリー選択（SoD 即時遮断）、全テーブル共通ページネーション・列固定・列幅調整、Before/After Diff 監査、`APP_DEFAULT_LOCALE=auto`、**50単体テスト + 16 E2E** 検証済み。

## クイックスタート

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/hero-banner.png" alt="IntelliHub v4.2 Architecture" width="100%" />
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
