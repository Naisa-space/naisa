# 나이사 문서 안내

조사일: 2026-12-09. 공개 Notion의 루트, `파트별 문서`, `공통 문서`에 직접 연결된 페이지와 ERD/개발환경 하위 페이지 본문을 확인했다. Notion 연결 앱은 다른 워크스페이스라 사용할 수 없어 공개 페이지의 읽기 데이터를 직접 확인했다.

## 저장소 문서

| 문서 | 역할 |
| --- | --- |
| [00_PROJECT_PROPOSAL.md](00_PROJECT_PROPOSAL.md) | 서비스 목표와 기술 방향 요약 |
| [01_PRD.md](01_PRD.md) | REQ-FUNC-001~045, MVP·확장 차이, MIBT |
| [02_MVP_SCOPE.md](02_MVP_SCOPE.md) | 정상·예외·상태·기능별 인수 기준 |
| [03_USER_FLOW.md](03_USER_FLOW.md) | 화면 전환 조건과 실패/복귀 흐름 |
| [04_SCREEN_SPEC.md](04_SCREEN_SPEC.md) | 최신 디자인 기준, 색·서체·3D·컴포넌트·화면 시안과 구현 차이 |
| [05_ARCHITECTURE.md](05_ARCHITECTURE.md) | Notion 시스템 구성과 적용한 FSD/Spring 경계 |
| [06_ERD.md](06_ERD.md) | 23개 테이블, 컬럼·타입·키·NULL·기본값·제약 |
| [07_API_SPEC.md](07_API_SPEC.md) | 비어 있는 원문 상태와 API 작성 기준 |
| [08_AGENTS.md](08_AGENTS.md) | Codex 하네스 진입점 안내 |
| [09_TEST_SCENARIO.md](09_TEST_SCENARIO.md) | 초기 빌드·기동 검증 시나리오 |
| [10_IMPLEMENTATION_PLAN.md](10_IMPLEMENTATION_PLAN.md) | MVP 구현 순서와 확장 계획 |
| [11_TEAM_OWNERSHIP.md](11_TEAM_OWNERSHIP.md) | 2인 도메인 기반 풀스택 R&R과 단계별 개발 계획 |
| [12_GIT_CONVENTION.md](12_GIT_CONVENTION.md) | 브랜치·커밋·PR 규칙 |
| [13_PHASE0_DECISIONS.md](13_PHASE0_DECISIONS.md) | 도메인 책임·관계와 확인 대기 결정 |
| [14_MIBT_SPEC.md](14_MIBT_SPEC.md) | MIBT 사용자 흐름·데이터·채점·저장·API·화면 통합 명세 |
| [16_PARTNER_ADMIN_GUIDE.md](16_PARTNER_ADMIN_GUIDE.md) | 이사업체·관리자용 화면 이용 가이드 |
| [17_DEPLOYMENT.md](17_DEPLOYMENT.md) | AWS EC2 운영 배포, HTTPS, GitHub Actions 자동 배포 |
| [18_SERVICE_METRICS.md](18_SERVICE_METRICS.md) | 방문자 통계 보는 법, k6 부하 테스트 실행·기록 |
| [MIBT_TYPES.md](MIBT_TYPES.md) | MIBT 12개 유형과 추천 스타일·색상 |
| [MIBT_QUESTIONS.md](MIBT_QUESTIONS.md) | MIBT 간단·심층 문항 및 선택지 계약 |
| [MIBT_SCORING.md](MIBT_SCORING.md) | MIBT 점수·동점·검증·저장 규칙 |
| [measurements/](measurements/README.md) | 보완 전후를 도구로 잰 수치와 측정 방법 |
| [troubleshooting/](troubleshooting/README.md) | 기능별로 부딪힌 문제의 증상·원인·해결·확인 |
| [learning/](learning/150-rag-server-walkthrough.md) | 구현 이유를 설명하는 서버 해설(예: 풍수 RAG) |
| [ENGINEERING_GUIDE.md](ENGINEERING_GUIDE.md) | 공통 개발 규칙·검증·완료 조건의 단일 기준 |

## Notion 원문 반영표

상태는 `확인`(본문 반영), `부분 확인`(이미지/임베드 상세 제외), `빈 페이지`, `안내 문구만`, `팀 결정으로 변경`으로 구분한다.

| Notion 페이지 | 원문 | 반영 경로 | 확인 상태 |
| --- | --- | --- | --- |
| 고민균 2세(루트) | [링크](https://quaint-talk-6c5.notion.site/4102205acd8880a6b16ac01c6a7e9def?pvs=213) | 이 문서 | 확인 |
| [나이사] 기획서 | [링크](https://quaint-talk-6c5.notion.site/4222205acd8880d29f72e36c49f607b2) | `00_PROJECT_PROPOSAL.md`, `01_PRD.md`, `02_MVP_SCOPE.md`, `05_ARCHITECTURE.md` | 부분 확인: 컨셉 이미지 상세 제외 |
| 요구사항 정의서 | [링크](https://quaint-talk-6c5.notion.site/4182205acd8880219801c116c1a73203) | `01_PRD.md` | 확인: REQ-FUNC-001~045 |
| 기능명세서 | [링크](https://quaint-talk-6c5.notion.site/4102205acd8880fea748d79b5c28e5a6) | `02_MVP_SCOPE.md` | 확인: WBS 표의 핵심 정상·예외·상태 보존 |
| 나이사 디자인 가이드 | [링크](https://quaint-talk-6c5.notion.site/4272205acd88801dac63f7e5afe80277) | `04_SCREEN_SPEC.md` | 확인; 2026-12-10 제공 상세 지침을 최신 기준으로 추가 반영 |
| 와이어프레임 · 시안 | [링크](https://quaint-talk-6c5.notion.site/4272205acd8880a9a5ebea416d6efeb0) | `04_SCREEN_SPEC.md`, `03_USER_FLOW.md` | 부분 확인: 10개 첨부 이미지 내부 상세 제외 |
| USER FLOW | [링크](https://quaint-talk-6c5.notion.site/4232205acd888071a5a1cedcacb79399) | `03_USER_FLOW.md`, `01_PRD.md` | 부분 확인: 도식 이미지 내부 상세 제외 |
| FE 개발 규칙 | [링크](https://quaint-talk-6c5.notion.site/4272205acd88804a8e7ff296a051af6e) | `ENGINEERING_GUIDE.md`, `frontend/AGENTS.md` | 확인; 원문 폴더안은 FSD 결정으로 변경 |
| BE 개발 규칙 | [링크](https://quaint-talk-6c5.notion.site/4272205acd888050b0f4e4618776de88) | `ENGINEERING_GUIDE.md`, `backend/AGENTS.md` | 확인; 도메인 내부 계층 결정 반영 |
| API 명세서 | [링크](https://quaint-talk-6c5.notion.site/4102205acd88806eba0fdeff719ff94e) | `07_API_SPEC.md` | 빈 페이지; 추정 계약 없음 |
| ERD & 테이블 명세서 | [링크](https://quaint-talk-6c5.notion.site/4182205acd8880acac6ccd2edb32aa51) | `06_ERD.md`, `13_PHASE0_DECISIONS.md` | 확인 |
| 나이사_ERD | [링크](https://quaint-talk-6c5.notion.site/5ec2205acd8883ffbc38810a09a0f660) | `06_ERD.md` | 확인: 23개 테이블·35개 관계 |
| 나이사_테이블_명세서 | [링크](https://quaint-talk-6c5.notion.site/bc12205acd8883209ef3017185b43549) | `06_ERD.md` | 확인: 지연 로드된 표 행까지 확인 |
| 시스템 아키텍처 | [링크](https://quaint-talk-6c5.notion.site/4232205acd8880969e29d0c55117b13f) | `05_ARCHITECTURE.md` | 부분 확인: 인포그래픽 상세 제외 |
| 코드 컨벤션 | [링크](https://quaint-talk-6c5.notion.site/4182205acd8880a18392f42e20dd2705) | `ENGINEERING_GUIDE.md` | 안내 문구만; 적용 결정 별도 표시 |
| 개발 환경 설정 | [링크](https://quaint-talk-6c5.notion.site/4182205acd88801eaae0fdf495b8cad8) | `ENGINEERING_GUIDE.md` | FE/BE 하위 페이지 본문 없음 |
| 개발 환경 FE | [링크](https://quaint-talk-6c5.notion.site/4182205acd88808a8a18f235a09e22c2) | `ENGINEERING_GUIDE.md` | 빈 페이지 |
| 개발 환경 BE | [링크](https://quaint-talk-6c5.notion.site/4182205acd88809fba48c6dafaa5abbb) | `ENGINEERING_GUIDE.md` | 빈 페이지 |
| Git 컨벤션 | [링크](https://quaint-talk-6c5.notion.site/4182205acd8880cc967ffcccb44b91bf) | `12_GIT_CONVENTION.md` | 확인 |
| Github 규칙 | [링크](https://quaint-talk-6c5.notion.site/4232205acd888053bff0f49dce110c41) | `12_GIT_CONVENTION.md`, PR 템플릿 | 확인 |
| 역할 분담 | [링크](https://quaint-talk-6c5.notion.site/42c2205acd8880f1aab9eb26d7a5cf64) | `11_TEAM_OWNERSHIP.md` | Notion은 빈 페이지; 별도 팀 합의 R&R 반영 |
| 그라운드 룰 | [링크](https://quaint-talk-6c5.notion.site/4182205acd88806c86efe9ad789005ce) | `11_TEAM_OWNERSHIP.md`, `12_GIT_CONVENTION.md` | 안내 문구만 |
| 트러블슈팅 | [링크](https://quaint-talk-6c5.notion.site/4182205acd888012aa22f5874932afe3) | `troubleshooting/` | 안내 문구만; 저장소에 기능별 기록을 둔다 |
| 아이디어 보드 | [링크](https://quaint-talk-6c5.notion.site/4182205acd8880db8730f5e3683d0d70) | 이 문서 | 빈 페이지 |
| 아이디어 공유 | [링크](https://quaint-talk-6c5.notion.site/4102205acd88804eb536f3a508d3a083) | 이 문서 | 빈 페이지 |
| 회의록 | [링크](https://quaint-talk-6c5.notion.site/4182205acd888054b59ed05207da0790) | 이 문서 | 빈 페이지 |
| 이슈 보드 | [링크](https://quaint-talk-6c5.notion.site/4182205acd88803d8a7ad537389686fa) | 이 문서 | 안내 문구만 |
| 로드맵 · 간트 차트 | [루트 내 보기](https://quaint-talk-6c5.notion.site/4102205acd8880a6b16ac01c6a7e9def?pvs=213) | 이 문서 | 인라인 데이터베이스 존재; 확정 결정은 식별하지 못함 |

## 범위 차이와 충돌

- 팀 결정은 AI 챗봇/기타 AI를 MVP, 이삿짐·부피·처분·견적을 확장으로 둔다. Notion 요구사항/기능명세/ERD의 M/S/C와 다르며 저장소 문서는 팀 결정을 현재 범위로 표시한다.
- MIBT의 명칭과 맞춤 데이터 확보 목적은 Notion에서 확인했다. 상세 문항·유형·채점은 첨부 자료 `NAISA_MIBT.zip`과 저장소 결정을 기준으로 `v1`을 정의했으며 사용자 검증 항목은 [MIBT 통합 명세](14_MIBT_SPEC.md)에 분리했다.
- 인증, 업로드 형식, 클라우드(AWS/OCI)는 원문 문서끼리 충돌한다.
- API 원문은 비어 있어 구현 계약을 추정하지 않았다. 역할 분담은 Notion 원문 대신 별도로 제공된 팀 합의 R&R을 적용했다.

## 외부 구조 참고

MAIRRY 저장소의 `AGENTS.md`, FE/BE AGENTS, `docs/ENGINEERING_GUIDE.md`, `scripts/README.md`, CI와 PR 템플릿을 2026-12-09 확인했다. 지침 읽기 순서, 공통 규칙 단일 관리, 검증 스크립트 재사용 방식만 반영했고 MAIRRY의 업무 코드·기술 스택은 사용하지 않았다.
