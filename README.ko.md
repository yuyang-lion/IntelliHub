<div align="center">

<img src="./docs/assets/logo.svg" width="88" height="88" alt="IntelliHub Logo" />

# IntelliHub · 智枢

**엔터프라이즈 MCP 및 스킬 관리 플랫폼**

[简体中文](./README.md) | [English](./README.en.md) | [Русский](./README.ru.md) | [日本語](./README.ja.md) | **한국어** | [Deutsch](./README.de.md)

[공식 웹사이트](https://yuyang-lion.github.io/IntelliHub/) · [인터랙티브 아키텍처](https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html) · [사용 설명서](./docs/intellihub_user_manual.md)

[![License: AGPL v3](https://img.shields.io/badge/License-AGPL_v3-blue.svg)](./LICENSE)
[![Vue 3](https://img.shields.io/badge/Frontend-Vue_3_+_Vite_6-42b883.svg)](./frontend-vue)
[![Spring Boot 3](https://img.shields.io/badge/Backend-Spring_Boot_3_+_Java_17-6db33f.svg)](./backend-java)
[![MySQL 8.0](https://img.shields.io/badge/Database-MySQL_8.0-4479a1.svg)](./backend-java/src/main/resources/sql/schema.sql)
[![Docker](https://img.shields.io/badge/Deploy-Docker_Compose-2496ed.svg)](./docker-compose.yml)

</div>

---

**IntelliHub(智枢)**는 기업용 **MCP(Model Context Protocol)** 도구와 **AI Skill(`SKILL.md`)**을 통합 등록·승인·배포하는 제로 트러스트 거버넌스 플랫폼입니다. Vue 3, Spring Boot 3, MyBatis-Plus, MySQL 8.0, `bpmn-js` 기반으로 단일 포트(`8080`)에서 즉시 실행할 수 있습니다.

## 핵심 기능

- **제로 트러스트 MCP 게이트웨이 & 게시 하드 록**: Streamable HTTP / SSE · JSON-RPC 2.0, OAuth 2.1 + OBO 격리, **24시간 이중 활성 키 교체**, `PUBLISHED && LISTED` 엄격 검증.
- **동적 카테고리 & Skill 배포(`SKILL.md`)**: `sys_category` 실시간 관리, `C01` 앱↔MCP 양방향 조회, AST 보안 스캔 및 **CLI / IDE JSON / Git / Zip** 원클릭 설치.
- **2계층 BPMN 2.0 결재 & 통합 프로세스 센터(`P06`)**: `CATEGORY > ORG > GLOBAL` 라우팅과 시뮬레이터(`C07`), 기존 `C04` 4단계 게이트웨이 점검이 통합된 `P06` 및 SoD 검증.
- **AI 듀얼 엔진 플레이그라운드 + HITL**: 최대 3개 Skill과 5개 Remote MCP 동시 마운트, AES-256 암호화 LLM(`C09`) 연동 및 고위험 작업 수동 승인(HITL).
- **엔터프라이즈 IAM & 3-Tab 전체 감사 센터(`C06`)**: DB 실시간 조직 인원 집계(`I01`/`I02`), 엄격한 JWT 인증, 재귀 마스킹 + **Before/After Diff 드로어**, CSV/JSON 내보내기. 6개 언어 자동 감지(`APP_DEFAULT_LOCALE=auto`), **22 단위 + 12 E2E** 통과.

## 빠른 시작

<p align="center">
  <a href="https://yuyang-lion.github.io/IntelliHub/architecture/intellihub_architecture.html" target="_blank">
    <img src="./docs/assets/hero-banner.png" alt="IntelliHub v4.0 Architecture" width="100%" />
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
