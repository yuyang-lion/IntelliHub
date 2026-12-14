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

- **제로 트러스트 MCP 게이트웨이**: Streamable HTTP / SSE 및 JSON-RPC 2.0 지원, OAuth 2.1 + OBO 격리, 도구 화이트리스트(Context Narrowing), DLP 마스킹 및 **24시간 이중 활성 키 교체**.
- **Skill 점진적 배포(`SKILL.md`)**: 다중 파일 디렉터리 미리보기, 프롬프트 주입/AST 보안 스캔, Cursor / Claude Code / Antigravity / Dify용 **CLI / IDE JSON / Git / Zip** 원클릭 설치.
- **BPMN 2.0 결재 및 워크플로 센터**: `bpmn-js` 시각적 디자이너, 통합 결재/위임 센터(`P06`), 직무 분리(SoD) 검증 및 최종 승인 시 자동 게시.
- **AI 듀얼 엔진 플레이그라운드 + HITL**: 최대 3개 Skill과 5개 Remote MCP 동시 마운트, AES-256 암호화 LLM 연동(`C09`) 및 고위험 작업 수동 승인(Human-in-the-Loop).
- **엔터프라이즈 IAM 및 전체 감사**: 엄격한 JWT Bearer 필터, 계정 잠금 시 즉시 세션 만료, TraceID/MessageID 추적 및 CSV 내보내기.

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
