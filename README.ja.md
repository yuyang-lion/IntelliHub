<div align="center">

<img src="./docs/assets/logo.svg" width="88" height="88" alt="IntelliHub Logo" />

# IntelliHub · 智枢

**エンタープライズ MCP・スキル & CLI 統合管理プラットフォーム**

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

**IntelliHub（智枢）**は、企業向けの **MCP（Model Context Protocol）**・**仮想統合 MCP（vMCP）**・**AI Skill（`SKILL.md`）**・**エンタープライズ CLI** を統合管理し、**フルチェーン Trace ウォーターフォール**・**Nacos サービス / OpenAPI 双方向同期**・**OWASP MCP ランタイム保護**・**SIEM リアルタイム配信**を備えたゼロトラスト・ガバナンス基盤です。Vue 3、Spring Boot 3、MyBatis-Plus、MySQL 8.0（**47テーブル**）、`bpmn-js` で構築され、単一ポート（`8080`）ですぐに稼働します。

## 主な機能（v4.8）

- **フルチェーン Trace ウォーターフォール & 性能・リスク分析（v4.8 新機能）**：vMCP・MCP ゲートウェイ・契約検証・SSRF・API/CLI サンドボックス・PII マスキングを `trace_span`（#47）で自動計測し、書込前に秘密鍵と PII を強制脱敏。監査 6 タブ目でガントチャート詳細（ワンクリック遷移）、P95/P99 低速ツール排行、部門別リスクプロファイルを提供。

- **Nacos サービス / OpenAPI 双方向同期（v4.7 新機能）**：既存 API ノーコード封装エンジンにネイティブ統合。Nacos クラスター・名前空間・認証情報（AES-256 暗号化＋`OutboundUrlGuard` SSRF 強制検証）を管理し、Spring Cloud / Dubbo マイクロサービスと OpenAPI を自動取得してワンクリックで制御下 MCP（`API_WRAPPER` + BPMN 2.0 承認 `MNC*`）を生成。さらに承認公開済み（`PUBLISHED & LISTED` かつ非遮断）の MCP / Skill を標準 `nacos-ai-registry/v1` 形式で Nacos AI Registry へプレビュー＆逆方向登録可能。

- **SIEM リアルタイム外出し + 透明 3 次元健全性診断 + 公式 MCP Registry API（v4.6 新機能）**：① **SIEM リアルタイム配信（監査 5 タブ目）**：`WEBHOOK_JSON` / `SPLUNK_HEC` / `OTLP_HTTP` / `SYSLOG_HTTP` の 4 プロトコル対応（AES-256 トークン暗号化・`OutboundUrlGuard` SSRF 強制検証・接続テスト診断）；② **0→100 透明加点式 3 次元健全性 & 診断レポートカード**：ブラックボックス基礎点を廃止し安全・安定・保守の各チェック項目 `checks` を全開示（ガードレール遮断で安定性を誤減点せず）、疑似波形を廃した **100% 実 DB 7 日間推移** を MCP / Skill / CLI 広場バッジと詳細展開カードに表示；③ **標準 MCP Registry API**：`GET /v1/servers` および `/v1/servers/{namespace}/{name}` を提供し、遮断中サービスを自動除外。

- **OWASP MCP ランタイムコンテンツ＆契約保護（v4.5 新機能）**：承認時の Tools 契約 SHA-256 ベースライン固定＋多言語 Prompt インジェクション検知により、上流 Rug-Pull 改ざんを即時遮断（`403 CONTRACT_DRIFT_BLOCKED`）。連携する vMCP バンドルは **異常 MCP のみ局所隔離** し正常ツールを継続稼働。さらに行単位 Diff・BPMN 2.0 再審査、および **応答 PII・秘密鍵リアルタイムマスキング**（鍵レッドライン強制ロック・ReDoS 検証・リアルタイム演習シミュレータ）を標準装備。

- **仮想統合 MCP（ロールバンドル / vMCP）& 動的ツール発見（v4.4 新機能）**：ネイティブ MCP・API プロキシ・CLI ラッパーの厳選ツールをロール別に **1 つのエンドポイント（`/mcp/bundle/{code}`）** へ統合。標準直接公開と **動的ツール発見（2 つのメタツールのみ公開・Token 65%+ 削減）** を切替可能。**従業員視点プレビュー（Preview as User）**＋ポリシー可視化、ポータル 1 設定導入、重複マウント防止通知および条件付き BPMN 承認を標準装備。

- **エンタープライズ CLI 管理プラットフォーム（v4.3 新機能）**：自社開発・商用ベンダー・OSS の CLI を統合管理。4 態動的フォーム（ソース種別 × 配布方式 × 実行モード + 実バイナリアップロード・SHA-256 検証）、**BPMN 2.0 必須承認**、マルチバージョン切替・ロールバック・リコール、ローカル旧版向け **プラットフォーム更新サービス**（`Bearer ih_pat_*` 認証）を提供。ローカル `ih` ゼロディスク認証注入＋プラグイン式実サンドボックス `CliSandboxExecutor`（`AUTO | SUBPROCESS | DOCKER`・出力マスク対応）、4 段階サブコマンド制御、**CLI→Skill 生成 & CLI→MCP 変換（`CLI_WRAPPER` ゲートウェイ実連携）**、`OutboundUrlGuard` 検証を標準装備。
- **ターゲットクライアント管理（v4.3 新機能）**：`Cursor` / `WorkBuddy` / `Claude Code` / `Antigravity` / `Dify` およびカスタムクライアントのディレクトリ・テンプレートを一元管理し、Skill・CLI 広場へ即時連携。
- **ゼロトラスト MCP ゲートウェイ & OIDC PKCE SSO**：Streamable HTTP / SSE・JSON-RPC 2.0、アプリ API Key（`app_live_*`）＋個人 PAT（`ih_pat_*`）、標準 OIDC PKCE (S256) + JWKS RS256、DB 共有アカウントロック（HTTP 423）、マルチタブ 401 同期回収を実装。
- **SSRF 外部接続防御・API ノーコード MCP 化・6 タブ監査**：`OutboundUrlGuard` による 4 つの必須ベースライン（API プロキシ＆CLI 配布元＆SIEM 送信先＆Nacos 接続先を同時保護）、動的 RBAC、全テーブル共通ページネーション・列固定、6 タブ監査ログ（MCP / CLI / 操作 Diff / セキュリティ / SIEM / Trace ウォーターフォール）、**93 単体テスト + 24 E2E + 6 言語ゲート（682×5）** 検証済み。

## クイックスタート

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/architecture.svg" alt="IntelliHub v4.8 Architecture" width="100%" />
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
