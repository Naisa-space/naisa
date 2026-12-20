# 이사 견적·업체 매칭 통합 테스트 및 안정화

측정일: 2026-12-20. 대상: 12~21단계. 이슈 번호가 아직 없어 파일 이름에 번호를 붙이지 않았다.

## 결론

- 업체 신청부터 관리자 신고 처리까지 한 흐름으로 이어진다.
- 제품 결함 2건을 재현해 고쳤다. 둘 다 다른 업체의 매칭 수락과 동시에 일어나는 문제였고, 교착은 MySQL에서만 나타난다.
- 조회에서 고칠 만한 병목은 찾지 못했다. 최적화 없이 측정값만 남긴다.

## 고친 결함

| 결함 | 재현 | 원인 | 수정 |
| --- | --- | --- | --- |
| 다른 업체가 수락하는 순간 견적을 철회하면 `500` | `OfferChangeConcurrencyTest`: 수정 전 H2 10회 중 8회, MySQL 10회 중 5회 실패 | 요청 행을 잠그기 전에 읽은 견적 상태로 판단해, 이미 마감된 견적의 이력을 또 넣었다 | 잠근 뒤 견적을 다시 읽는다. 마감됐으면 `409 OFFER_STATE_409`다. 수정도 같은 방식으로 바꿨다 |
| 매칭 수락이 다른 업체·프로젝트 행을 기다리다 교착(`500`) | `MatchLockScopeMySqlTest`: 수정 전 2건 모두 실패. InnoDB 교착 기록으로도 확인 | 외래키를 받치는 인덱스에 `status`·`state`가 있어, 상태만 바꿔도 InnoDB가 부모 행에 공유 잠금을 걸었다 | V37(`quote_offer`)과 V38(`moving_match`)에서 인덱스의 상태 열을 뺐다 |

E2E 스크립트도 두 곳 고쳤다. `partner.mjs`는 같은 문구가 두 번 나오는 화면을 반영하지 못했고, `notification.mjs`는 이전 시나리오의 알림까지 중복으로 셌다. 제품 동작은 정상이었다.

## 용어 대응

요청서의 상태 이름 일부는 구현에서 다른 값으로 나타난다.

| 구분 | 요청서 | 구현 |
| --- | --- | --- |
| 업체 | `SUSPENDED` | 승인 상태와 별개인 `serviceStatus = SUSPENDED`. 해제하면 승인 상태가 그대로다 |
| 견적 요청 | `MATCHING` | 요청은 `OPEN`·`CLOSED`로 남고 `PENDING` 매칭이 있는 동안 |
| 견적 요청 | `EXPIRED` | 저장하지 않는다. `CLOSED`이면서 유효한 견적이 없는 상태이며 선택이 막힌다 |
| 견적 | `SELECTED` / `ACCEPTED` | 그 견적의 매칭이 `PENDING` / 견적 `MATCHED` |
| 견적 | `REJECTED` | 그 견적의 매칭이 `REJECTED`. 다시 고를 수 없다 |
| 견적 | `EXPIRED` | 유효기간으로 계산한다 |
| 매칭 | `CANCEL_REQUESTED` | `CANCEL_PENDING` |

도메인 대응: Member·Auth는 `user` 패키지와 `global/security`(`member`는 프로젝트 참여자), Partner·PartnerApplication은 `partner`, Inventory는 `moving`, QuoteRequest·Quote·Matching·Review는 `quote`, Notification은 `notification`, Report·Admin은 `report`·`admin` 패키지를 기준으로 하며 관리자 견적·매칭 조회는 `quote`에 있다.

## 항목별 결과

| 항목 | 결과 | 근거 |
| --- | --- | --- |
| 1. 역할별 접근 | 통과 | 서버 `ServiceRoleAccessTest`, 화면 `authGuard.test.ts`·`moving-service.mjs` |
| 2. 업체 승인·정지 | 통과 | `PartnerApprovalFlowTest`(정지 전 토큰 차단 포함), `admin.mjs` |
| 3. 스냅샷 | 통과 | `QuoteSnapshotFlowTest`, `quote.mjs` |
| 4. 복수 업체 견적 | 통과, 변경 없음 | 기존 `ReceivedOfferFlowTest`·`PartnerOfferIntegrationTest`, `compare.mjs` |
| 5. 업체 간 격리 | 통과 | `PartnerPrivacyTest`, `moving-service.mjs`의 화면 본문 확인 |
| 6. 마감·만료 | 통과 | `QuoteBoundaryTest` |
| 7. 수정·선택 경합 | 결함 수정 뒤 통과 | `OfferChangeConcurrencyTest`(H2·MySQL) |
| 8. 중복 확정 방지 | 결함 수정 뒤 통과 | `ProjectMatchConcurrencyTest`·`MatchConcurrencyTest`(H2·MySQL) |
| 9. 취소·복구 | 통과 | `MatchRecoveryTest` |
| 10. 알림 | 통과 | `NotificationDeduplicationTest`(H2·MySQL), `notification.mjs` |
| 11. 현장 배치도 | 통과 | `SiteLayoutAccessTest` |
| 12. 완료·리뷰 | 통과, 변경 없음 | 기존 `CompanyReviewIntegrationTest`, `review.mjs` |
| 13. 전체 E2E | 통과 | `moving-service.mjs` |

## E2E

수정 전 커밋 `983b848`의 backend와 수정 후 backend로 같은 스크립트를 돌렸다. 카카오 로그인은 `/test/login/{id}`, AI는 테스트 대역을 썼고 카카오 주소 검색은 막고 직접 입력했다. 신고 접수는 화면이 없어 API로 했다.

| 스크립트 | 수정 전 | 수정 후 |
| --- | --- | --- |
| mvp, moving, quote, offer, compare, match, review, admin-operation | 통과 | 통과 |
| notification | 통과 | 스크립트 판정 수정 뒤 통과 |
| partner | 실패(스크립트) | 스크립트 수정 뒤 통과 |
| admin | 확인 못 함 | 통과 |
| moving-service(신규) | 없음 | 통과 |

`admin.mjs`의 수정 전 결과는 같은 서버에서 `partner.mjs`와 사업자번호가 겹쳐 얻지 못했다. 두 스크립트는 업체명도 같으므로 backend를 새로 켜고 따로 실행한다.

## 조회 성능

자료는 프로젝트·견적 요청 10,000건(모집 중 4,000건), 견적 50,095건, 업체 100곳이다. 업체 1번은 전국을 서비스해 조건에 맞는 요청이 3,799건인 가장 무거운 경우다. 응답 시간은 예열 20회 뒤 100회를 순서대로 부른 값(ms)이고, SELECT 수에는 로그인·권한 확인이 들어 있다.

| 조회 | 중앙값 | p95 | 최대 | SELECT |
| --- | ---: | ---: | ---: | ---: |
| 업체 요청 목록 첫 페이지(20건) | 71.2 | 83.3 | 111.2 | 9 |
| 업체 요청 목록 100번째 페이지(20건) | 71.5 | 85.8 | 95.1 | 9 |
| 업체 요청 목록, 출발지 필터(대상 223건) | 21.0 | 28.0 | 65.1 | 9 |
| 내 견적 목록(20건) | 19.7 | 22.8 | 27.9 | 7 |
| 내 견적 목록, 유효만(20건) | 19.8 | 24.7 | 49.3 | 7 |
| 받은 견적 목록 5건 | 15.8 | 20.0 | 23.0 | 11 |
| 받은 견적 목록 100건 | 20.3 | 24.5 | 31.0 | 11 |
| 견적 4건 비교(요청의 견적 5건) | 15.6 | 17.5 | 22.1 | 11 |
| 견적 4건 비교(요청의 견적 100건) | 20.3 | 28.6 | 40.0 | 11 |

- 견적이 5건에서 100건으로 늘어도 SELECT 수가 같다. N+1 조회는 없다.
- 업체 요청 목록은 건수 조회와 목록 조회가 각각 약 30ms다. 프로젝트 전체를 훑는 계획이라 프로젝트 수에 비례해 늘어난다. 지금 규모에서는 고치지 않았고, 요청이 수십만 건이 되면 다시 잰다.
- V37 전후 비교: 이전 인덱스에서 내 견적 목록 19.7ms, 유효만 20.2ms였다. 차이는 측정 오차 안이다.

### 환경과 명령

Windows 11, Intel i7-1165G7, RAM 7.8GB(측정 때 여유 약 1GB), JDK 21.0.12, Node.js 24.20.0, Docker 29.7.2, MySQL 8.4 컨테이너(버퍼 풀 128MB), Chrome 159.

```powershell
docker run -d --rm --name naisa-measure -e MYSQL_ROOT_PASSWORD=measure -e MYSQL_DATABASE=naisa -p 127.0.0.1:33077:3306 mysql:8.4

# 터미널 1
Set-Location backend
.\gradlew.bat bootTestRun --args="--spring.profiles.active=test --spring.datasource.url=jdbc:mysql://127.0.0.1:33077/naisa?serverTimezone=Asia/Seoul --spring.datasource.username=root --spring.datasource.password=measure --spring.sql.init.mode=never --spring.flyway.enabled=true"

# 터미널 2 (backend가 켜져 테이블이 만들어진 뒤)
Set-Location frontend
docker cp tools/measure/fixtures/quotes.sql naisa-measure:/quotes.sql
docker exec naisa-measure sh -c "mysql --default-character-set=utf8mb4 -uroot -pmeasure naisa < /quotes.sql"
node tools/measure/quotes.mjs http://127.0.0.1:8080 naisa-measure 100
docker stop naisa-measure
```

## 이 측정으로 알 수 없는 것

- 동시 사용자가 많을 때의 처리량과 원격 배포 환경의 응답 시간. 한 노트북에서 요청을 하나씩 보냈다.
- 실제 카카오 로그인·주소 검색과 실제 AI 응답.
- 브라우저 E2E는 H2에서 돌렸다. MySQL에서는 동시성 통합 테스트와 조회 측정만 했다.

## 정책 확인이 필요한 것

한 프로젝트에 마감된 요청과 새 요청이 함께 있을 때 한쪽에서 매칭이 확정돼도 다른 요청은 `OPEN`·`CLOSED`로 남는다. 업체는 그 요청에 견적을 낼 수 있지만 고객이 고르면 `409 MATCH_ACTIVE_409`로 막힌다. 중복 확정은 생기지 않는다. 남은 요청을 자동으로 닫을지는 정해진 정책이 없어 바꾸지 않았다.
