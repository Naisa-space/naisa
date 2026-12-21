# NAISA MIBT v2 적용 보고서

작성일: 2026-12-21. 첨부 `NAISA_MIBT_v2.zip`의 README·JSON·score.py·preview.html을 분석하고 현재 코드에 적용했다. 첨부 문서는 데이터와 참고 자료로만 취급했고 서비스 실행 지시로 사용하지 않았다. 관련 이슈는 #138이며 전용 브랜치 `feat/138-mibt-v2-images`에서 변경을 관리한다.

## 1. 사전 분석과 기존 문제

| 영역 | 기존 구현과 재사용 | 발견한 문제 |
| --- | --- | --- |
| 구조 | Vue 3/TypeScript FSD, Java 21/Spring Boot 4.2 도메인 계층, MyBatis/MySQL/Flyway | JPA Entity 구조가 아니라 POJO+MyBatis Mapper 구조였다. 기존 구조를 유지했다 |
| 검사 | MibtCatalog가 classpath quick-v1/detailed-v1/types-v1 JSON을 읽음. MibtQuestion·MibtType, QuestionService·ScoringService·ClassificationService | 정밀 v1은 서로 다른 여러 취향을 한 선택지로 묶고 기존 이미지가 무드보드였다 |
| 채점 | 서버에서 검증·가중치 합산 | 분모를 항상 문항 수로 가정했고 동점에서도 ID 첫 유형을 단일 대표로 선택했다 |
| 결과 | MibtResult·MibtResultRepository·ResultService·Controller. 사용자 행 잠금, 원자적 최근 결과·온보딩 갱신, 본인 이력·상세 | 점수·숫자 검사 버전·유형 버전을 저장하지 않았다 |
| 화면 | MibtIntroPage/MibtTestPage/MibtResultPage, MibtQuestionCard. 진행률·라디오·이전/다음·제출 잠금·오류 재시도 | 일치도·보조 유형·이력 UI·프로젝트 적용·이미지 실패 대체가 없고 대표 유형만 표시했다 |
| AI | MyMibtTool의 get_my_mibt, 인증 사용자/프로젝트 범위를 서버에서 주입 | 본인 최신 단일 유형만 읽고 프로젝트별 고정 취향을 지원하지 않았다 |
| 프로젝트 | ProjectService 소유권·멤버십과 소유자 행 잠금 | 명시적 검사 결과 연결이 없었다 |
| 자산 | Backend static/mibt/images, Vite·Nginx가 /mibt/images만 프록시 | SPA 라우트와 분리한 기존 전달 구조를 재사용했다 |

공통 ApiResponse·BusinessException·ErrorCode·CSRF·JWT/가입완료 검사를 유지했다. 기존 DB 마이그레이션 파일은 수정하지 않았다. 새 라이브러리·의존성은 추가하지 않았다.

## 2. 주요 변경 사항

- ZIP 비교: quick.json과 types.json은 기존 JSON과 동등하므로 quick-v1/testVersion 1 및 mibt-types-v1 유지. 정밀은 모든 30문항의 선택지·가중치가 바뀌어 detailed-v2/testVersion 2 적용.
- 신규 채점은 공동 대표 정책을 반영한 score-v2. 선택지에 연결된 유형 개수를 3으로 가정하지 않는다.
- 12개 유형의 첨부 이름·색상·스타일·키워드는 그대로 사용한다. 설명은 기존 설명을 유지하고 소재는 문항·키워드 기반 materials-v1 보충 파일로 관리한다.
- 신규 일치도를 저장해 제출·최근·상세·이력·AI 조회가 동일한 저장값을 사용한다. 과거 결과는 재계산하지 않는다.
- 한 문항씩 응답, 이미지 2×2, 진행률, 응답 유지, 실패 재시도, 중복 클릭 방지, 모바일, 라디오·포커스·alt·체크 아이콘을 제공한다.
- 결과에 공동 대표 전체·설명·이미지·스타일·소재·가구 키워드·팔레트·독립 일치도·보조 유형·이력·저장 안내·재검사·정밀 검사 유도를 제공한다.
- 결과를 소유한 프로젝트에 명시적으로 적용하면 참여자에게 공유하고 AI 추천 기준으로 사용한다. 재검사해도 프로젝트는 기존 적용 결과를 유지한다. 배치·설정 변경은 없다.

## 3. 변경 파일

아래 목록은 이번 변경의 소스·명세·검증 파일이다. WebP는 폴더 단위로 표시한다.

- `backend/src/main/java/com/naisa/domain/chat/service/MyMibtTool.java`
- `backend/src/main/java/com/naisa/domain/mibt/controller/MibtController.java`
- `backend/src/main/java/com/naisa/domain/mibt/controller/ProjectMibtController.java`
- `backend/src/main/java/com/naisa/domain/mibt/domain/MibtCatalog.java`
- `backend/src/main/java/com/naisa/domain/mibt/domain/MibtMode.java`
- `backend/src/main/java/com/naisa/domain/mibt/domain/MibtPreference.java`
- `backend/src/main/java/com/naisa/domain/mibt/domain/MibtResult.java`
- `backend/src/main/java/com/naisa/domain/mibt/repository/MibtResultRepository.java`
- `backend/src/main/java/com/naisa/domain/mibt/repository/ProjectMibtRepository.java`
- `backend/src/main/java/com/naisa/domain/mibt/service/MibtClassificationService.java`
- `backend/src/main/java/com/naisa/domain/mibt/service/MibtResultService.java`
- `backend/src/main/java/com/naisa/domain/mibt/service/MibtScoringService.java`
- `backend/src/main/java/com/naisa/domain/mibt/service/ProjectMibtService.java`
- `backend/src/main/resources/db/migration/V41__mibt_v2_snapshots.sql`
- `backend/src/main/resources/mibt/detailed-v2.json`
- `backend/src/main/resources/mibt/materials-v1.json`
- `backend/src/test/java/com/naisa/domain/mibt/MibtMigrationMySqlTest.java`
- `backend/src/test/java/com/naisa/domain/mibt/controller/MibtIntegrationTest.java`
- `backend/src/test/java/com/naisa/domain/mibt/service/MibtScoringServiceTest.java`
- `backend/src/test/resources/schema-h2.sql`
- `docs/03_USER_FLOW.md`
- `docs/04_SCREEN_SPEC.md`
- `docs/06_ERD.md`
- `docs/07_API_SPEC.md`
- `docs/09_TEST_SCENARIO.md`
- `docs/14_MIBT_SPEC.md`
- `docs/MIBT_QUESTIONS.md`
- `docs/MIBT_SCORING.md`
- `docs/MIBT_TYPES.md`
- `docs/ENGINEERING_GUIDE.md` — AI 공동 작성자·생성 서명을 커밋·PR에 넣지 않는 사용자 요청 반영
- `docs/MIBT_V2_IMPLEMENTATION.md`
- `docs/mibt/questions/detailed-v2.json`
- `docs/mibt/questions/detailed-v2.md`
- `frontend/src/entities/mibt/api/mibtApi.test.ts`
- `frontend/src/entities/mibt/api/mibtApi.ts`
- `frontend/src/entities/mibt/model/types.ts`
- `frontend/src/entities/user/api/userApi.ts`
- `frontend/src/features/answer-mibt-question/ui/MibtQuestionCard.vue`
- `frontend/src/pages/mibt-intro/ui/MibtIntroPage.vue`
- `frontend/src/pages/mibt-result/ui/MibtResultPage.vue`
- `frontend/src/pages/mibt-test/ui/MibtTestPage.vue`
- `frontend/src/pages/mypage/ui/MyPage.vue`
- `frontend/tools/e2e/mibt-v2.mjs`
- `backend/src/main/resources/static/mibt/images/v2/*.webp` — 원본 WebP 84개
- `docs/assets/mibt/{question-mobile,result-desktop,joint-mobile}.png` — 실제 화면 캡처 3개
- `docs/assets/mibt/{live-living-room,live-sofa,live-lighting}.png` — 기본 5173 서비스의 실제 사진 문항 캡처 3개

## 4. DB 및 API

V41__mibt_v2_snapshots.sql:

- mibt_result.result_type NULL 허용: 신규 공동 대표에서는 단일 유형을 지정하지 않는다.
- test_version INT DEFAULT 1, type_version VARCHAR(30) DEFAULT mibt-types-v1, scores_json TEXT NULL 추가.
- 과거 행·유형·공동 유형·유사 유형·문항/채점 버전·시각을 변경하지 않는다. 과거 scores_json은 NULL이며 API에서는 빈 맵이다.
- project_mibt_preference(project_id PK, result_id, applied_by, applied_at)로 결과 연결만 저장한다. 소유자 행을 잠근 뒤 본인 결과 소유권을 검사한다.
- 문항·유형 seed는 추가하지 않는다. 기존 버전별 JSON 자원을 사용하므로 중복 등록이 없다. Flyway 재실행은 적용할 신규 migration 0건임을 검증했다.

기존 결과 경로는 유지한다. 문항 응답에 testVersion, 결과에 testVersion·typeVersion·preference(primaryTypes, secondaryTypes, scores, types)를 추가한다. 단독 대표의 resultType·recommendation은 유지하고 신규 공동 대표에서 두 필드는 null이다. 과거 resultType은 그대로다. /users/me 요약 type도 신규 공동 대표에서는 null이며 UI는 공동 대표 취향으로 표시한다.

추가 API:

- GET /api/mibt/types: 가입 완료 사용자에게 12유형 추천 정보를 제공.
- PUT /api/projects/{projectId}/mibt-preference: 소유자+CSRF, 본문 {"resultId":41}, 본인 결과만 적용.
- GET /api/projects/{projectId}/mibt-preference: 구성원, 적용 결과 또는 null. 공유한 결과만 프로젝트 범위로 조회하며 개인 결과 상세의 본인 제한은 유지.

정확한 오류·응답·권한은 [API 명세](07_API_SPEC.md#mibt-v2-확장-계약-2026-12-21), [ERD](06_ERD.md#mibt-v2-스냅샷-확장-v41) 참조.

## 5. 채점 알고리즘

유형별로 선택한 가중치를 합산한다. 최대 가능 점수는 각 문항에서 해당 유형이 얻을 수 있는 최대 선택지 가중치를 합산한다. 일치도 = 획득 점수 / 최대 가능 점수 × 100, 소수 둘째 자리 HALF_UP. 첨부에서는 모든 유형이 매 문항에 정확히 한 번 1점으로 등장하므로 분모는 각 검사 문항 수와 같다.

분수의 교차 곱으로 반올림 전에 순위·동점을 판단한다. 최고점 전체를 공동 대표로 반환하고, 최고점보다 낮고 차이가 10점 이내인 유형을 보조·유사 유형으로 반환한다. 목록은 점수 내림차순·ID 오름차순으로 고정한다. 일치도는 확률이 아니며 합계 100을 요구하지 않는다.

검증은 누락·중복·null·잘못된 문항/선택지·다른 모드·비활성 버전 제출을 차단한다. 클라이언트가 보낸 점수와 유형 필드는 채점에 사용하지 않는다. 서버가 같은 답에 같은 분류를 산출하며 재검사 이력 ID·시각은 별도로 생성한다.

## 6. 이미지 적용·최적화

- 원본 WebP 84개 = 선택지 72개 + 대표 12개, 총 1,357,534 bytes(약 1.29 MiB). ZIP과 84개 파일을 바이트 단위로 대조해 모두 동일했다. PNG·Base64로 변환하지 않았다.
- 새 자산은 /mibt/images/v2/. 과거 /mibt/images/*.webp는 변경하지 않아 과거 결과 이미지도 유지된다.
- 문항 ID/선택지 ID와 JSON image 파일명을 전수 확인했다. 브라우저에서 선택지 72개·대표 12개 HTTP 200 및 WebP 응답을 확인했다.
- 현재 문항의 최대 4개 이미지만 DOM에 두고 loading=lazy, decoding=async를 사용한다. 첫 정밀 문항에서 다른 문항의 이미지가 요청되지 않음을 검사했다.
- 원본과 가까운 1.13 비율과 object-contain으로 확대·잘림을 피한다. 실패하면 설명으로 선택 가능하고 alt·라디오·체크 표시를 유지한다.
- preview.html은 이미지·라벨 검토에만 사용했다. 실제 서비스에는 기존 Vue 컴포넌트와 디자인 토큰을 사용했다. 이미지가 AI 생성 예시임을 결과 화면에 표시한다.

화면 캡처: [모바일 문항](assets/mibt/question-mobile.png), [데스크톱 결과](assets/mibt/result-desktop.png), [공동 대표 모바일](assets/mibt/joint-mobile.png). 캡처 PNG는 실행 화면 기록이며 첨부 WebP 변환본이 아니다.

## 7. 최초 적용 검증 결과

호스트는 Java 8이고 pnpm이 PATH에 없어 Docker의 Java 21/Node 24.15.0 환경에서 저장소와 같은 검증 명령을 실행했다. 개발용 기존 DB·컨테이너와 분리한 naisa-mibt-verify MySQL 8.4에서 브라우저를 실행했다.

| 검증 | 결과 |
| --- | --- |
| Backend ./gradlew clean test build | 전체 580개 중 579 통과, 1 건너뛰기, 실패 0 |
| 추가 공동 대표 저장·클라이언트 점수 무시 및 MIBT API 회귀 | 최신 MibtIntegrationTest 19개 통과 |
| MySQL Testcontainers | v6→v40→v41, 과거 사용자·정밀 v1 결과 보존, migration 재실행 0건 통과 |
| Java 채점 | 두 모드×12유형 단독 대표 경로, 가중치·독립 최대점·동점·10점 경계·표시 반올림·순서 무관·비정상 응답 차단 통과 |
| Frontend lint:check / type-check | 통과 |
| Frontend 단위 테스트 | 764개 통과 |
| Storybook Chromium/접근성 | 43개 통과 |
| Vite production / Storybook build | 통과 |
| 실제 브라우저 E2E | 간편10/정밀30 완주, 응답 유지, 결과·이력, 실패 후 재제출·중복 클릭, 프로젝트 적용 통과 |
| 모바일·이미지 | 375px 2×2·가로 넘침 없음, 이미지 실패 대체, 현재 문항 로딩, 72+12 WebP, 공동 대표 렌더링 통과 |
| ZIP 무결성 / git diff --check | JSON 동등성·WebP 원본 일치, 공백 오류 없음 |

건너뛴 1개는 기존 FurnitureScanEvalTest.evaluateGoldenSet이며 MIBT와 무관한 선택 실행 평가다. 유료/외부 실모델은 호출하지 않았다. 챗봇 회귀는 기존 FakeAiModelClient 기반 통합 테스트와 프로젝트 적용 결과를 실제 MyMibtTool에 조회하는 통합 테스트로 검증했다. 기존 3D/Storybook 번들 크기와 비치명적 개발 도구 경고는 유지했다.

## 8. 남은 문제·개선 사항

- 통계적 분류 정확도·이미지 의미 대응의 사용자 연구는 별도 필요하다. 12유형 도달 가능성과 데이터 정합성은 자동 검증했다.
- 서버 제출 멱등 키는 기존과 같이 없다. UI는 중복 클릭을 차단하지만 응답 유실 후 재시도는 새 이력이 될 수 있다.
- 과거 결과는 원응답·일치도가 저장되지 않아 점수 복원이 불가능하다. 점수를 추정하거나 v2 가중치로 재계산하지 않는다.
- 기존 개인 결과 API의 전체 이력 반환은 유지했다. 이력이 커지면 페이지네이션이 필요하다.
- 실제 LLM 응답 품질은 외부 모델을 연결한 사용자 검토가 필요하다. 추천 취향은 전달하지만 배치를 자동 변경하지 않는다.

## 9. 로컬 실행·확인

일반 개발 환경은 기존 README의 .env와 DB 설정을 사용한다. 새 DB를 만들거나 기존 테이블을 삭제할 필요가 없다. Backend 시작 시 Flyway가 V41을 적용한다.

```powershell
# 저장소 루트. 기존 개발 컨테이너를 새 코드로 갱신한다.
docker compose up -d --build
# http://localhost:5173/mibt
```

Java 21·Node 24.15.0·pnpm 10.34.7이 설치된 환경의 표준 검증:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify-backend.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\verify-frontend.ps1
```

별도 일회용 local/demo DB와 Vite 개발 서버(`pnpm dev`)를 띄우고 브라우저 E2E를 실행한다. 스크립트는 개발 서버의 공통 API 모듈을 사용하므로 Nginx 프로덕션 빌드 대신 Vite에 연결한다. 프로젝트·검사 이력을 생성하므로 실제 사용자 DB에는 실행하지 않는다. 시연 자격증명 파일 내용은 출력하지 않는다.

```powershell
cd frontend
node tools/e2e/mibt-v2.mjs http://localhost:5173 <일회용-시연-자격증명파일> <캡처폴더>
```

이번 검증용 로컬 Compose 파일은 .local/mibt-verify-compose.yaml과 .local/mibt-runtime-compose.yaml에 남겼다(비공개 로컬 설정, Git 제외). 일회용 검증 UI는 http://localhost:15173/mibt, Backend는 18080이며 기존 개발 5173/8080과 분리되어 있다. 검증 DB와 시연 자격증명은 .local/mibt-runtime에만 사용하며 Git에서 제외한다.

## 10. 기본 접속 환경의 사진 반영 확인

최초 완료 시점에는 새 사진을 별도 검증 환경(15173)에서 확인했고, 사용자가 평소 접속한 5173은 기존 이미지의 컨테이너가 계속 실행 중이었다. 후속 확인에서 이 누락을 발견해 기본 backend/frontend 이미지를 빌드하고 실행 컨테이너를 갱신했다. DB 컨테이너·볼륨은 유지했으며 Flyway V41만 추가 적용했다. 기존 시연 로그인 활성 상태도 유지했다.

수행: `docker compose build backend frontend`, 기존 시연 로그인 환경 변수(`DEMO_LOGIN_ENABLED=true`)를 유지한 `docker compose up -d --no-deps backend frontend`. Backend 테스트·bootJar 및 Frontend lint/typecheck/build를 포함한 이미지 빌드가 통과했다.

기본 5173의 Nginx 서비스에 실제 로그인한 브라우저에서 detailed-v2, 이미지 18문항/72선택지의 화면 라벨·이미지 URL·전달된 원본 WebP 바이트를 전부 대조해 일치를 확인했다. 검증 과정에서 검사 결과를 제출하거나 기존 가구 배치를 변경하지 않았다.

기본 서비스 캡처: [거실 문항](assets/mibt/live-living-room.png), [소파 문항](assets/mibt/live-sofa.png), [조명 문항](assets/mibt/live-lighting.png). 확인 주소는 http://localhost:5173/mibt/test/detailed 이다. 구버전 화면을 열어 둔 브라우저는 새로고침하면 새 스크립트와 사진 경로를 사용한다.

## 11. PR 최종 검증

이슈 #138 / 브랜치 `feat/138-mibt-v2-images`. 로그인 PR #134가 머지된 최신 main(`513fc7a`)에서 브랜치를 새로 만들었다. 원본 MIBT 변경은 임시 보관 후 복원했고 공통 UI와 겹친 사진 카드의 hover 제거 충돌을 해결했다. 프로젝트 선택은 main의 `UiSelect`를 사용하며 대응 E2E도 갱신했다.

- Backend Java 21 `./gradlew clean test build`: 전체 584개 중 583개 통과, 1개 건너뛰기, 실패 0개.
- Frontend Node 24.15.0: lint·typecheck, 단위 테스트 769개, Storybook Chromium·접근성 테스트 53개, Vite production·Storybook build 통과.
- 최신 main을 반영한 실제 브라우저에서 간편·정밀 완주, 응답 유지·제출 재시도·중복 클릭 차단·375px 카드·공동 대표·프로젝트 적용·이미지 72+12개 확인을 다시 통과했다.
- 커밋은 사용자 Git 계정으로 BE·FE·문서로 분리한다. AI 공동 작성자·생성 서명을 추가하지 않는다.
