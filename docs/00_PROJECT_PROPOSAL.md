# 나이사 프로젝트 제안서

## 서비스 목표

나이사는 이사할 집의 평면도와 보유 가구 정보를 바탕으로 사용자가 가구 배치를 미리 구성하고 공유하도록 돕는 서비스다. AI 챗봇과 기타 AI 기능은 배치 과정의 탐색과 의사결정을 지원한다.

## 현재 제품 범위

- **MVP**: 계정·프로젝트·협업 공간, 평면도, 가구, 배치 편집·저장·공유, MIBT, AI 챗봇과 기타 AI 기능
- **확장**: 이삿짐 목록, 예상 부피 계산, 처분 목록, 이사 견적
- **확인 대기**: MIBT 문항·채점·결과 유형, AI 제공자와 모델, 인증 방식, 업로드 형식, API 계약

Notion의 기존 요구사항과 ERD에는 이삿짐·처분·견적이 핵심 범위처럼 포함되어 있으나, 현재 팀 결정은 이를 확장 범위로 둔다. 상세 요구사항과 차이는 [PRD](01_PRD.md), 기능별 상태와 예외는 [MVP 범위](02_MVP_SCOPE.md)를 따른다.

## 기술 방향

- Frontend: Vue 3, TypeScript, Vite, Vue Router, Feature-Sliced Design
- Backend: Java 21, Spring Boot, 도메인 기반 계층형 구조
- 검증: 저장소 `scripts/`를 로컬과 CI에서 공통 사용
- 협업: GitHub Flow, Conventional Commits, PR 기반 main 반영

## 출처

- [[나이사] 기획서](https://quaint-talk-6c5.notion.site/4222205acd8880d29f72e36c49f607b2)
- [요구사항 정의서](https://quaint-talk-6c5.notion.site/4182205acd8880219801c116c1a73203)
- [Notion 반영 현황](README.md)

