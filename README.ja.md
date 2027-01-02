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

- **4ドメインオンライン評価ベンチマーク＆LIVE 実実行（`/console/c16` · v5.2 新機能）**：MCP・Skill・CLI・vMCP 専用評価モード、登録済み資産の検索バインドと 4 資産管理画面からのワンクリック評価、**JSON / JSONL / CSV / YAML** ファイル一括インポート（自動マスキング付き）＆4 テンプレート、読み取り専用テスト Fixture、**安全演習（DRY_RUN）↔ LIVE 実プラグイン実行**（高危書き込みは自動ゼロ副作用遮断）、2版 Diff マトリクス＆BPMN 承認ゲートを搭載。
- **統合従業員ワークベンチ（`/portal/workbench` · v5.1）**：ログイン後のデフォルトホーム画面。8 項目の完全なトップナビ、`⌘K` グローバル検索（資産・承認待ちのリアルタイム補完＆AI 実験場連携）、左サイドのプロフィール / PAT / 7 日間呼び出し推移＆設定ドロワー、SoD-001 承認カードの **その場承認詳細モーダル**、4 タブの利用可能資産および推奨資産を一元表示。
- **4 位一体 AI 能力マーケット & ゲートウェイ**：Remote（Streamable HTTP / SSE）および Local MCP の統合管理と JSON-RPC 2.0 ゲートウェイ、ロール別 **仮想統合 MCP（vMCP）& 動的ツール発見**（2 メタツールのみで Token 65%+ 削減）、`SKILL.md` 準拠の **AI Skill 広場 & カスタマイズ可能なターゲットクライアント管理**、さらに自社/商用/OSS 混在の **エンタープライズ CLI 管理**（ローカル `ih` ゼロディスク認証＆非同期 HITL ＋ クラウド実サンドボックス `SUBPROCESS`/`DOCKER`、4 段階サブコマンド制御、PAT 更新サービス、Skill/MCP 変換）を提供。
- **既存システム連携 & エコシステム互換**：OpenAPI 取り込みによる既存 REST API ノーコード MCP 化、**Nacos サービス / OpenAPI 双方向同期**（Spring Cloud / Dubbo 取得→承認付き MCP 化、公開済み資産の Nacos AI Registry 逆登録）、公式準拠 **MCP Registry API（`GET /v1/servers`）**、MCP / Skill / CLI 共通のマルチバージョン切替・ロールバックワークベンチを搭載。
- **ゼロトラスト認証 & OWASP ランタイム保護**：アプリ API Key（`app_live_*`）と個人 PAT（`ih_pat_*`）の 24 時間デュアルアクティブ更新、**防 Rug-Pull 契約 SHA-256 ベースライン＆自動遮断**（vMCP 内では異常ソースのみ局所隔離）、**応答 PII・秘密鍵レッドラインのリアルタイムマスキング**、および API/Nacos/CLI/SIEM を同時保護する 4 基準線 **SSRF 外部接続ファイアウォール（`OutboundUrlGuard`）** を実装。
- **企業 IAM・OIDC PKCE SSO・BPMN 2.0 承認・チャネルコネクター**：多階層組織、DB 駆動の動的 RBAC と `dataScope` 隔離、職務分掌（SoD）、標準 OIDC PKCE (S256) + JWKS RS256、DB 423 ロックアウト、`bpmn-js` 可視化ワークフロー設計に加え、Feishu / Slack / DingTalk / WeCom / Teams / Google Chat / カスタムチャネルを統合管理する「チャネルコネクター」（企業アプリ `App ID / Secret`・Webhook 両対応＆実 HTTP 疎通テスト）および 6 言語モバイル承認 H5（`/m/approve/:orderNo`）を提供。
- **フルチェーン可観測性・健全性診断・SIEM 監査**：6 タブ改ざん防止監査センター（MCP / CLI / 操作 Diff / セキュリティ / SIEM / **フルチェーン Trace ウォーターフォール**）、P95/P99 低速ツール＆部門リスク分析、0→100 透明 3 次元健全性診断カードとポリシー可視化トポロジ、および 4 プロトコル対応 **SIEM リアルタイム配信**（有界キュー・再試行付き）。
- **分散マルチレプリカ HA・K8s 配信・AI 実験場・6 言語**：ゼロ依存 JDK RESP2 Redis クライアントによる自動切替（`APP_STATE_MODE=AUTO`：Redis 未設定時は単体メモリで即稼働、設定時は Lua QPS 制限・Pub/Sub キャッシュ/遮断ブロードキャスト・HITL 原子ロック・K8s `/health/live` & `/ready` 優雅停止を自動有効化）、クラスター HA 管理画面、標準 **Helm Chart（`deploy/helm/intellihub/`）**、2 レプリカ `docker-compose.ha.yml`、および Skill + MCP 同時マウント実験場と 6 言語配信を提供。

## 他ソリューションとの比較

| 機能領域 | **IntelliHub** | 軽量 MCP プロキシ | MCP レジストリ | 汎用 Agent プラットフォーム |
| :--- | :---: | :---: | :---: | :---: |
| **4 種 AI 資産の統合管理**（MCP / vMCP / Skill / CLI） | **標準搭載** | MCP 転送のみ | カタログのみ | アプリ・フロー編排中心 |
| **vMCP ロールバンドル & 動的ツール発見（Token 65%+ 削減）** | **標準搭載** | 一部対応 | 非対応 | 手動選択が必要 |
| **既存 API ノーコード MCP 化 & Nacos 双方向同期** | **標準搭載** | 限定的 | 非対応 | 手動プラグイン定義 |
| **エンタープライズ CLI 管理（ゼロディスク `ih` + サンドボックス）** | **標準搭載** | 非対応 | 非対応 | 非対応 |
| **OWASP ランタイム保護（防 Rug-Pull / PII・秘密鍵 / SSRF）** | **標準搭載** | 基本認証のみ | 非対応 | 限定的 |
| **BPMN 2.0 承認・SoD・高危 HITL・Trace ウォーターフォール・SIEM** | **標準搭載** | アクセスログのみ | 非対応 | 会話ログ中心 |

## よくある質問（FAQ）

<details>
<summary><strong>Q1. Dify や Coze などの Agent プラットフォームとの違いは？</strong></summary>
補完関係にあります。Agent 基盤がプロンプトや会話フローを担うのに対し、IntelliHub は企業内の MCP・vMCP・Skill・CLI の承認、ゼロトラスト実行、OWASP ランタイム保護、SIEM 監査を一元管理するガバナンス基盤です。
</details>

<details>
<summary><strong>Q2. vMCP の「動的ツール発見」はなぜ Token を 65%+ 削減できるのですか？</strong></summary>
数多くのツール定義を毎回 LLM コンテキストへ展開せず、<code>discover_tools</code> と <code>invoke_tool</code> の 2 メタツールのみを公開します。Agent は必要なツールだけを検索して呼び出せるため、プロンプト消費とクライアントのツール数上限エラーを同時に解消できます。
</details>

<details>
<summary><strong>Q3. 閉域網（オンプレミス）や単一ノードでもすぐ動かせますか？</strong></summary>
はい。MySQL 8.0 のみで単一ポート（<code>8080</code>）の Fat JAR または Docker Compose として即稼働します。外部インターネット接続や Redis は必須ではありません。
</details>

<details>
<summary><strong>Q4. 公式 MCP Registry API や既存 SIEM と連携できますか？</strong></summary>
はい。<code>GET /v1/servers</code>（<code>mcp-registry/v0.1</code> 準拠）による安全なサービス発見と、Webhook JSON / Splunk HEC / OTLP HTTP / Syslog HTTP によるリアルタイム SIEM 配信を標準搭載しています。
</details>

## アーキテクチャ & クイックスタート

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/architecture.svg" alt="IntelliHub Architecture" width="100%" />
  </a>
</p>

```bash
# Docker Compose（単体 / 2レプリカ HA）& Kubernetes Helm
git clone https://github.com/yuyang-lion/IntelliHub.git
cd IntelliHub
cp .env.example .env   # DB パスワードと安全なランダム鍵を設定
docker compose up -d --build
# 2レプリカ HA + Redis + Nginx: docker compose -f docker-compose.ha.yml up -d --build
# Kubernetes Helm: helm upgrade --install intellihub ./deploy/helm/intellihub -n intellihub --create-namespace
```

```bash
# ローカル単一ポート起動
cp .env.example .env
./scripts/build-and-start.sh
```

## お問い合わせ

エンタープライズ導入のご相談やコラボレーションについては、以下までお気軽にご連絡ください。

- **メール**：[bjauto@gmail.com](mailto:bjauto@gmail.com)
- **課題・ご要望**：[GitHub Issues](https://github.com/yuyang-lion/IntelliHub/issues)

## ライセンス

本プロジェクトは **[GNU Affero General Public License v3.0 (AGPLv3)](./LICENSE)** の下で公開されています。
