<div align="center">

<img src="./docs/assets/logo.svg" width="88" height="88" alt="IntelliHub Logo" />

# IntelliHub · 智枢

**엔터프라이즈 MCP 및 스킬 관리 플랫폼**

[简体中文](./README.md) | [English](./README.en.md) | [Русский](./README.ru.md) | [日本語](./README.ja.md) | **한국어** | [Deutsch](./README.de.md)

[공식 웹사이트](https://yuyang-lion.github.io/IntelliHub/) · [인터랙티브 아키텍처](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [사용 설명서](./docs/intellihub_user_manual.md)

[![CI](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml/badge.svg)](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml)
[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](./LICENSE)
[![Vue 3](https://img.shields.io/badge/Frontend-Vue_3_+_Vite_6-42b883.svg)](./frontend-vue)
[![Spring Boot 3](https://img.shields.io/badge/Backend-Spring_Boot_3_+_Java_17-6db33f.svg)](./backend-java)
[![MySQL 8.0](https://img.shields.io/badge/Database-MySQL_8.0-4479a1.svg)](./backend-java/src/main/resources/sql/schema.sql)
[![Docker](https://img.shields.io/badge/Deploy-Docker_Compose-2496ed.svg)](./docker-compose.yml)

</div>

---

**IntelliHub(智枢)**는 기업용 **MCP(Model Context Protocol)** 도구와 **AI Skill(`SKILL.md`)**을 통합 등록·승인·배포하는 제로 트러스트 거버넌스 플랫폼입니다. Vue 3, Spring Boot 3, MyBatis-Plus, MySQL 8.0(33개 테이블), `bpmn-js` 기반으로 단일 포트(`8080`)에서 즉시 실행할 수 있습니다.

## 핵심 기능 (v4.2)

- **제로 트러스트 MCP 게이트웨이 & 계층형 자격 증명**: Streamable HTTP / SSE · JSON-RPC 2.0, 앱 API Key(`app_live_*`) + 개인 PAT(`ih_pat_*`) 이중 정책, 24시간 키 교체 및 `PUBLISHED && LISTED` 엄격 검증.
- **기업용 OIDC PKCE SSO & 운영 인증 강화**: 표준 **OIDC Authorization Code + PKCE (S256) + JWKS RS256** 서명 검증, `attrMapping` 및 최초 로그인 자동 계정 생성(`ssoAutoProvision`) 지원; 운영 모드(`APP_DEMO_MODE=false`)에서 모의 로그인 차단, DB 기반 다중 인스턴스 잠금(**HTTP 423**), 동적 `sessionTtlHours`, `APP_INIT_PASSWORD` 마이그레이션 및 멀티 탭 401 동기화 구현.
- **네트워크 및 아웃바운드 SSRF 보안**: `OutboundUrlGuard` 4대 필수 보안 기준선, 기본 안전/허용 목록 전용 모드, 즉시 차단/모의 실행 전환, 실시간 URL 테스트, 도메인·HTTPS 인증서 관리 및 BPMN 2.0 결재 연동 네트워크 개통 신청.
- **기존 API 노코드 MCP 래핑 & 통합 멀티버전 워크벤치**: OpenAPI / 수동 HTTP / 게이트웨이 동기화 데이터소스와 AES-256 암호화 인증을 `/mcp/v1/{mcpCode}` 실제 HTTP 프록시로 연결하며, MCP·Skill 멀티버전 BPMN 전환 및 원클릭 롤백 지원.
- **동적 RBAC · 3-Tab 감사 · 6개 언어 자동 감지**: DB 동적 메뉴(`iam_permission_menu`), 2단 조직 트리 선택기(SoD 실시간 차단), 전체 테이블 페이징·열 고정·너비 조절, Before/After Diff 감사, 6개 언어 자동 감지, **50개 단위 테스트 + 16 E2E** 통과.

## 빠른 시작

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/hero-banner.png" alt="IntelliHub v4.2 Architecture" width="100%" />
  </a>
</p>

```bash
# Docker Compose
git clone https://github.com/yuyang-lion/IntelliHub.git
cd IntelliHub
cp .env.example .env   # DB 비밀번호 및 보안 키 설정
docker compose up -d --build
# http://127.0.0.1:8080 접속
```

```bash
# 로컬 단일 포트 실행
cp .env.example .env
./scripts/build-and-start.sh
```

## 라이선스

본 프로젝트는 **[GNU Affero General Public License v3.0 (AGPLv3)](./LICENSE)** 라이선스를 따릅니다.
