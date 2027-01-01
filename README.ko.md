<div align="center">

<img src="./docs/assets/logo.svg" width="88" height="88" alt="IntelliHub Logo" />

# IntelliHub · 智枢

**엔터프라이즈 MCP · AI Skill · CLI 통합 관리 플랫폼**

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

**IntelliHub(智枢)**는 기업용 **MCP(Model Context Protocol)**, **가상 통합 MCP(vMCP)**, **AI Skill(`SKILL.md`)**, **엔터프라이즈 CLI**를 통합 등록·승인·배포하며 **전체 체인 Trace 워터폴**, **Nacos 서비스 / OpenAPI 양방향 동기화**, **OWASP MCP 런타임 보호**, **SIEM 실시간 스트리밍**을 제공하는 제로 트러스트 거버넌스 플랫폼입니다. Vue 3, Spring Boot 3, MyBatis-Plus, MySQL 8.0(**47개 테이블**), `bpmn-js` 기반으로 단일 포트(`8080`)에서 즉시 실행할 수 있습니다.

## 핵심 기능 (v4.8)

- **전체 체인 Trace 워터폴 및 성능·보안 리스크 프로필 (v4.8 신규)**: vMCP·MCP 게이트웨이·계약 검증·SSRF·API/CLI 샌드박스·PII 마스킹 구간을 `trace_span`(#47)으로 자동 수집하며 저장 전 비밀키/PII를 강제 마스킹합니다. 감사 6번째 탭에서 간트 워터폴 상세(원클릭 드릴다운), P95/P99 느린 도구 순위 및 부서별 보안 리스크 분석을 제공합니다.

- **Nacos 서비스 / OpenAPI 양방향 동기화 (v4.7 신규)**: 기존 API 노코드 래핑 엔진에 네이티브 통합되어 Nacos 클러스터·네임스페이스·인증(AES-256 암호화 + `OutboundUrlGuard` SSRF 검증)을 관리합니다. Spring Cloud / Dubbo 마이크로서비스와 OpenAPI를 자동 수집해 원클릭으로 제어형 MCP(`API_WRAPPER` + BPMN 2.0 승인 `MNC*`)를 생성하며, 승인·게시된(`PUBLISHED & LISTED`, 비차단) MCP / Skill 메타데이터를 표준 `nacos-ai-registry/v1` 형식으로 Nacos AI Registry에 미리보기 및 역방향 등록할 수 있습니다.

- **SIEM 실시간 로그 전송 + 투명 3차원 건강도 + 표준 MCP Registry API (v4.6 신규)**: ① **SIEM 실시간 전송(감사 5번째 탭)**: `WEBHOOK_JSON` / `SPLUNK_HEC` / `OTLP_HTTP` / `SYSLOG_HTTP` 4종 프로토콜, AES-256 토큰 암호화, `OutboundUrlGuard` SSRF 강제 검증 및 테스트 진단 지원; ② **0→100 투명 가산식 3차원 건강도 및 진단 리포트 카드**: 불투명 기본 점수를 폐지하고 보안·안정·유지 항목별 `checks`를 투명 공개(가드레일 차단 시 안정성 미감점), 가짜 파형 대신 **100% 실제 DB 7일 추이**를 MCP / Skill / CLI 광장 배지와 상세 확장 카드에 표시; ③ **공식 MCP Registry API**: `GET /v1/servers` 및 `/v1/servers/{namespace}/{name}` 제공(차단된 MCP 자동 제외).

- **OWASP MCP 런타임 콘텐츠 및 계약 보호 (v4.5 신규)**: 승인 시 Tools 계약 SHA-256 기준선을 고정하고 다국어 Prompt 인젝션/도구 오염을 탐지해 Rug-Pull 변조 시 즉시 차단(`403 CONTRACT_DRIFT_BLOCKED`)하며, 연동 vMCP 번들은 **이상 MCP만 부분 격리**해 정상 도구를 무중단 유지합니다. 행 단위 Diff·BPMN 2.0 재심사 및 **응답 PII·비밀키 실시간 마스킹**(키 레드라인 강제 잠금·ReDoS 방지·실시간 시뮬레이터)을 기본 탑재했습니다.

- **가상 통합 MCP(직무 번들 / vMCP) 및 동적 도구 검색 (v4.4 신규)**: 네이티브 MCP·API 프록시·CLI 래퍼의 선별 도구를 직무별 **단일 엔드포인트(`/mcp/bundle/{code}`)**로 통합하고, 직접 노출 및 **동적 도구 검색(2개 메타 도구만 노출 · 토큰 65%+ 절감)** 모드를 지원합니다. **직원 관점 미리보기(Preview as User)** + 보안 토폴로지, 포털 1-URL 간편 연동, 중복 마운트 방지 알림 및 조건부 BPMN 승인을 제공합니다.

- **엔터프라이즈 CLI 관리 플랫폼 (v4.3 신규)**: 자체 개발·상용 벤더·오픈소스 CLI를 통합 거버넌스합니다. 4-상태 동적 생성 폼(출처 × 배포 방식 × 실행 모드 + 실제 바이너리 업로드 및 SHA-256 검증), **BPMN 2.0 필수 승인**, 멀티버전 전환/롤백/리콜, 로컬 구버전용 **플랫폼 업데이트 서비스**(`Bearer ih_pat_*`), 로컬 `ih` 제로 디스크 자격 증명 주입 + 플러그형 실제 클라우드 샌드박스 `CliSandboxExecutor`(`AUTO | SUBPROCESS | DOCKER`, 출력 마스킹), **CLI→Skill / CLI→MCP(`CLI_WRAPPER` 실제 게이트웨이 브리지)** 및 `OutboundUrlGuard` 아웃바운드 검증을 지원합니다.
- **대상 클라이언트 관리 (v4.3 신규)**: `Cursor`, `WorkBuddy`, `Claude Code`, `Antigravity`, `Dify` 및 관리자 정의 클라이언트의 설치 경로·명령 템플릿을 중앙 관리하고 Skill/CLI 광장에 실시간 연동합니다.
- **제로 트러스트 MCP 게이트웨이 & OIDC PKCE SSO**: Streamable HTTP / SSE · JSON-RPC 2.0, 앱 API Key(`app_live_*`) + 개인 PAT(`ih_pat_*`), 표준 OIDC PKCE (S256) + JWKS RS256, DB 기반 잠금(HTTP 423) 및 멀티 탭 401 동기화.
- **SSRF 보안 · 노코드 API 래핑 · 6-Tab 감사**: `OutboundUrlGuard` 4대 보안 기준선(API 프록시·CLI 배포 소스·SIEM 엔드포인트·Nacos 서버 동시 보호), 동적 RBAC, 전 테이블 페이징/열 고정, 6-Tab 감사 로그(MCP / CLI / 관리자 Diff / 보안 / SIEM / Trace 워터폴), **93개 단위 테스트 + 24 E2E + 6개 언어 게이트(682×5)** 통과.

## 빠른 시작

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/architecture.svg" alt="IntelliHub v4.8 Architecture" width="100%" />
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
