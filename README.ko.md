<div align="center">

<img src="./docs/assets/logo.svg" width="88" height="88" alt="IntelliHub Logo" />

# IntelliHub · 智枢

**엔터프라이즈 MCP · AI Skill · CLI 통합 관리 플랫폼**

[简体中文](./README.md) | [English](./README.en.md) | [Русский](./README.ru.md) | [日本語](./README.ja.md) | **한국어** | [Deutsch](./README.de.md)

[공식 웹사이트](https://yuyang-lion.github.io/IntelliHub/) · [인터랙티브 아키텍처](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [사용 설명서](./docs/intellihub_user_manual.md) · [릴리스 노트 (Releases)](https://github.com/yuyang-lion/IntelliHub/releases)

[![CI](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml/badge.svg)](https://github.com/yuyang-lion/IntelliHub/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/yuyang-lion/IntelliHub?color=2563eb)](https://github.com/yuyang-lion/IntelliHub/releases)
[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](./LICENSE)
[![Vue 3](https://img.shields.io/badge/Frontend-Vue_3_+_Vite_6-42b883.svg)](./frontend-vue)
[![Spring Boot 3](https://img.shields.io/badge/Backend-Spring_Boot_3_+_Java_17-6db33f.svg)](./backend-java)
[![MySQL 8.0](https://img.shields.io/badge/Database-MySQL_8.0-4479a1.svg)](./backend-java/src/main/resources/sql/schema.sql)
[![Docker](https://img.shields.io/badge/Deploy-Docker_Compose-2496ed.svg)](./docker-compose.yml)

</div>

---

**IntelliHub(智枢)**는 기업용 **AI 역량 통합 거버넌스 및 제로 트러스트 게이트웨이 플랫폼**입니다. 조직 내 분산된 **MCP(Model Context Protocol) 서버, 가상 통합 MCP(vMCP 직무 번들), AI Skill(`SKILL.md`), 엔터프라이즈 CLI**를 등록·결재·호출·런타임 보호·전체 체인 관측까지 하나의 라이프사이클로 통합 관리합니다. Vue 3, Spring Boot 3, Java 17, MyBatis-Plus, MySQL 8.0, `bpmn-js` 기반으로 단일 포트(`8080`)와 6개 언어 자동 감지를 즉시 지원합니다.

> 📌 버전별 신규 기능 및 변경 이력은 **[GitHub Releases](https://github.com/yuyang-lion/IntelliHub/releases)**에서 확인하세요.

## 플랫폼 핵심 기능

- **4도메인 온라인 평가 벤치마크 & LIVE 실제 실행(`/console/c16` · v5.2 신규)**: MCP·Skill·CLI·vMCP 전용 평가 모드, 등록 자산 검색 바인딩 및 4개 자산 관리 페이지 원클릭 이동, **JSON / JSONL / CSV / YAML** 파일 일괄 업로드(자동 마스킹)·4도메인 템플릿·읽기 전용 테스트 Fixture, **안전 시뮬레이션(DRY_RUN) ↔ LIVE 실제 플러그인 실행**(고위험 쓰기 자동 무부작용 차단), 2버전 Diff 매트릭스 및 BPMN 결재 게이트를 제공합니다.
- **통합 임직원 워크벤치(`/portal/workbench` · v5.1)**: 로그인 후 기본 홈 화면. 8개 항목의 전체 상단 내비게이션, `⌘K` 전역 명령 검색(자산·결재 실시간 자동완성 및 AI 실험실 연계), 좌측 프로필/PAT/7일 호출 추이 및 설정 드로어, SoD-001 결재 카드 **인플레이스 상세 모달**, 4탭 권한 자산 및 추천 자산을 한곳에 통합.
- **4-in-1 AI 역량 센터 및 마켓플레이스**: Remote(Streamable HTTP/SSE) 및 Local MCP 게이트웨이(JSON-RPC 2.0)와 온라인 Tool Inspector, 직무별 **가상 통합 MCP(vMCP) & 동적 도구 검색**(메타 도구 2개로 토큰 65%+ 절감 · 직원 관점 미리보기), `SKILL.md` 표준 **AI Skill 광장 & 대상 클라이언트 템플릿 관리**, 자체/상용/오픈소스 통합 **엔터프라이즈 CLI 관리 플랫폼**(로컬 `ih` 제로 디스크 자격 증명 주입·비동기 HITL + 클라우드 샌드박스 `SUBPROCESS`/`DOCKER`, 4단계 가드레일, PAT 업데이트 서비스, Skill/MCP 원클릭 변환).
- **레거시 API 노코드 통합 및 생태계 연동**: OpenAPI 기반 레거시 REST API 노코드 MCP 래핑, **Nacos 서비스 / OpenAPI 양방향 동기화**(Spring Cloud/Dubbo 수집→BPMN 승인 MCP 생성 및 승인 자산의 Nacos AI Registry 역등록), 표준 **MCP Registry API(`GET /v1/servers`)**, MCP·Skill·CLI 통합 멀티버전 전환/롤백 워크벤치.
- **제로 트러스트 보안 및 OWASP 런타임 보호**: 앱 API Key(`app_live_*`) + 개인 PAT(`ih_pat_*`) 24시간 이중 활성 로테이션, **안티 Rug-Pull 계약 SHA-256 기준선 및 자동 차단**(vMCP 번들 내 이상 소스 부분 격리), **응답 PII 및 잠금 비밀키 레드라인 실시간 마스킹**, API·Nacos·CLI·SIEM을 동시 보호하는 4대 기준선 **SSRF 아웃바운드 방화벽(`OutboundUrlGuard`)**.
- **기업 IAM · OIDC PKCE SSO · BPMN 2.0 결재 및 채널 커넥터**: 다계층 조직, DB 기반 동적 RBAC 및 `dataScope` 격리, 직무 분리(SoD), 표준 OIDC PKCE(S256) + JWKS RS256, DB 423 계정 잠금, `bpmn-js` 워크플로 디자이너, Feishu/Slack/DingTalk/WeCom/Teams/Google Chat 및 커스텀 채널을 지원하는 미니멀 **채널 커넥터**(기업 앱 `App ID/Secret`·Webhook 듀얼 모드 및 실제 연결 테스트)와 6개 언어 모바일 H5 결재(`/m/approve/:orderNo`)를 제공합니다.
- **풀체인 관측성 · 3D 건강도 · SIEM 감사**: 6-Tab 위변조 방지 감사 센터(MCP / CLI / 관리자 Diff / 보안 / SIEM / **전체 체인 Trace 워터폴**), P95/P99 느린 도구 및 부서별 보안 리스크 분석, 0→100 투명 3차원 자산 건강도 리포트 및 보안 정책 토폴로지, 4종 프로토콜 **SIEM 실시간 스트리밍**(유계 큐·지수 백오프 재시도).
- **분산 멀티 레플리카 HA · K8s 배포 · AI 실험실 · 6개 언어**: 무의존성 JDK RESP2 Redis 클라이언트 기반 자동 전환(`APP_STATE_MODE=AUTO`: Redis 미설정 시 단일 노드 메모리로 즉시 구동, 설정 시 Lua QPS 제한·Pub/Sub 캐시/차단 브로드캐스트·HITL 원자 락·K8s `/health/live` & `/ready` 우아한 종료 자동 활성), 클러스터 HA 관측 콘솔, 표준 **Helm Chart(`deploy/helm/intellihub/`)**, 2-레플리카 `docker-compose.ha.yml`, Skill + MCP 동시 마운트 실험실 및 6개 언어 지원.

## 주요 솔루션과의 비교

| 핵심 역량 | **IntelliHub** | 경량 MCP 프록시 | MCP 레지스트리 | 범용 Agent 플랫폼 |
| :--- | :---: | :---: | :---: | :---: |
| **4종 AI 자산 통합 거버넌스** (MCP / vMCP / Skill / CLI) | **기본 내장** | MCP 라우팅 전용 | 메타데이터 전용 | 앱/워크플로 오케스트레이션 |
| **vMCP 직무 번들 & 동적 도구 검색 (토큰 65%+ 절감)** | **기본 내장** | 일부 지원 | 미지원 | 앱별 수동 선택 |
| **레거시 API 노코드 래핑 & Nacos 양방향 동기화** | **기본 내장** | 제한적 | 미지원 | 수동 플러그인 설정 |
| **엔터프라이즈 CLI 관리 (제로 디스크 `ih` + 클라우드 샌드박스)** | **기본 내장** | 미지원 | 미지원 | 미지원 |
| **OWASP 런타임 가드 (안티 Rug-Pull / PII·비밀키 / SSRF)** | **기본 내장** | 기본 인증/제한 | 미지원 | 제한적 필터링 |
| **BPMN 2.0 결재 · SoD · 고위험 HITL · Trace 워터폴 · SIEM** | **기본 내장** | 접속 로그 전용 | 미지원 | 대화 추적 중심 |

## 자주 묻는 질문 (FAQ)

<details>
<summary><strong>Q1. Dify, Coze 같은 Agent 빌더와 어떤 관계인가요?</strong></summary>
상호 보완 관계입니다. Agent 빌더가 대화·프롬프트 오케스트레이션을 담당한다면, IntelliHub는 그 아래에서 기업용 MCP·vMCP·Skill·CLI 자산의 승인, 제로 트러스트 게이트웨이, 런타임 보안, 감사 추적을 통합 거버넌스합니다.
</details>

<details>
<summary><strong>Q2. vMCP 동적 도구 검색은 어떻게 토큰을 65%+ 절감하나요?</strong></summary>
수십~수백 개의 도구 스키마를 매 요청마다 컨텍스트에 싣는 대신 <code>discover_tools</code>와 <code>invoke_tool</code> 2개의 메타 도구만 노출합니다. 에이전트가 필요한 도구만 검색·호출하므로 토큰 비용과 클라이언트 도구 수 제한 경고를 동시에 해결합니다.
</details>

<details>
<summary><strong>Q3. 폐쇄망(사내망)이나 단일 서버에서도 바로 실행할 수 있나요?</strong></summary>
네. MySQL 8.0과 단일 포트(<code>8080</code>) Fat JAR 또는 Docker Compose만으로 즉시 배포할 수 있으며, 외부 인터넷이나 별도 Redis 구성 없이도 모든 핵심 기능이 동작합니다.
</details>

<details>
<summary><strong>Q4. 공식 MCP Registry API와 기업 SIEM 연동을 지원하나요?</strong></summary>
네. <code>GET /v1/servers</code>(<code>mcp-registry/v0.1</code> 호환) 표준 조회 API와 Webhook JSON / Splunk HEC / OTLP HTTP / Syslog HTTP 실시간 SIEM 스트리밍을 기본 제공합니다.
</details>

## 아키텍처 & 빠른 시작

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/architecture.svg" alt="IntelliHub Architecture" width="100%" />
  </a>
</p>

```bash
# Docker Compose (단독 / 2-레플리카 HA) & Kubernetes Helm
git clone https://github.com/yuyang-lion/IntelliHub.git
cd IntelliHub
cp .env.example .env   # DB 비밀번호 및 보안 키 설정
docker compose up -d --build
# 2-레플리카 HA + Redis + Nginx: docker compose -f docker-compose.ha.yml up -d --build
# Kubernetes Helm: helm upgrade --install intellihub ./deploy/helm/intellihub -n intellihub --create-namespace
```

```bash
# 로컬 단일 포트 실행
cp .env.example .env
./scripts/build-and-start.sh
```

## 문의하기

엔터프라이즈 도입 상담, 아키텍처 논의 및 협업 문의는 아래로 연락해 주세요.

- **이메일**: [bjauto@gmail.com](mailto:bjauto@gmail.com)
- **이슈 및 제안**: [GitHub Issues](https://github.com/yuyang-lion/IntelliHub/issues)

## 라이선스

본 프로젝트는 **[GNU Affero General Public License v3.0 (AGPLv3)](./LICENSE)** 라이선스를 따릅니다.
