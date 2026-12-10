# 도메인 모델

## 1. 모델링 원칙

- Notion ERD/테이블 명세의 데이터 개념을 현재 팀 범위에 맞게 도메인 경계로 재구성한 초안이다.
- Notion API 명세서는 비어 있고, ERD는 팀의 최신 MVP 범위 변경 전 문서이므로 그대로 구현 계약으로 사용하지 않는다.
- 도메인은 자기 규칙과 저장을 책임지고, 다른 도메인의 저장소를 직접 사용하지 않는다. 필요한 데이터는 상대 도메인의 공개 서비스로 조회한다.
- HTTP 요청·응답 DTO는 컨트롤러 경계에 두며 서비스와 도메인 모델은 HTTP 타입에 의존하지 않는다.

## 2. MVP 도메인 제안

| 도메인 | 책임 | 주요 데이터 후보 | 핵심 규칙 후보 |
| --- | --- | --- | --- |
| `user` | 사용자 식별과 인증 연결 | `app_user`, `oauth_identity` | 카카오 회원번호로 식별하며 이메일로 병합하지 않음 |
| `project` | 집 한 곳의 이사 준비 단위와 일정 | `move_project` | Notion에서는 프로젝트 생성과 워크스페이스를 1:1로 생성 |
| `workspace` | 멤버, 초대, 편집/조회 권한과 협업 | `project_member`, `project_invite` | 소유자는 프로젝트에, 참여자는 멤버십에 기록 |
| `preference` | MIBT 응답과 결과 관리 | 아직 ERD 없음 | 문항·채점·저장 규칙 확정 전 스키마 고정 금지 |
| `floorplan` | 평면도 원본, 축척, 벽·방·문·창 구조 | `file_asset`, `floor_plan` | Notion은 프로젝트당 현재 도면 0~1개와 구조 JSON을 제안 |
| `furniture` | 기본 모델과 프로젝트별 가구 원장 | `furniture_model`, `furniture_item` | 이름·치수·수량·보유/구매/처분 상태 관리 |
| `layout` | 실제 가구 배치, 편집 이력, 저장 버전과 공유 | `furniture_placement`, `edit_event`, `layout_version`, `share_link` | 좌표·회전·충돌·문 간섭·버전 규칙을 책임짐 |
| `chat` | 남이사 대화와 컨텍스트 조율 | 아직 ERD 없음 | 배치는 조회만 하고 변경은 사용자의 명시적 배치 동작으로 수행 |

Notion ERD에는 `move_project` 중심 23개 테이블과 35개 관계가 있으나, AI/MIBT 저장 모델은 아직 없다.

### 워크스페이스와 페이지 (2026-12-11 결정)

피그마의 파일·페이지·버전 기록과 같은 구조를 쓴다.

- 워크스페이스는 이사 갈 집 하나다. 집을 두 곳 비교하면 워크스페이스도 두 개다. `move_project` 한 건과 1:1이다.
- 워크스페이스에는 페이지가 하나 이상 있다. 페이지는 같은 집의 배치안이며 평면도 구조, 가구 배치, 벽지를 각각 가진다.
- 버전은 어느 시점의 모든 페이지를 담은 고정본이다. 복원하기 전의 작업도 버전으로 남긴다.
- 평면도 등록을 포함한 작업 기능은 모두 워크스페이스 안에서 이뤄진다. 로그인과 마이페이지는 밖에 있다.
- 공동 편집은 WebSocket으로 같은 워크스페이스를 함께 편집하는 방식이다. 동시 수정 충돌 처리 방식은 아직 정하지 않았다.

원문 ERD는 프로젝트당 도면 하나를 가정한다. 서버 저장을 구현할 때 바꿀 점은 [ERD](06_ERD.md)에 적었다.

## 3. 확장 도메인

팀 결정에 따라 다음은 MVP 구현 범위 밖에 둔다.

| 도메인 | 책임 | 주요 데이터 후보 |
| --- | --- | --- |
| `moving` | 자동/수동 이삿짐과 예상 부피 | 가구 원장 조회, `manual_cargo` |
| `disposal` | 처분 상세, 알림, 사진, 지역 안내 | `disposal_detail`, `disposal_notice`, `item_photo`, `waste_guide` |
| `quote` | 조건, 요청, 업체 견적과 매칭 | `move_condition`, `quote_request`, `quote_offer`, `moving_match` |

확장 도메인은 요구사항이 승인될 때 실제 패키지와 프론트엔드 슬라이스를 만든다.

## 4. 도메인 관계 제안

```text
User ── Project ── WorkspaceMembership
          ├─ FloorPlan
          ├─ Furniture ── Placement ── LayoutVersion ── ShareLink
          ├─ PreferenceTest / PreferenceResult (상세 확인 대기)
          └─ ChatSession / ChatMessage (저장 여부 확인 대기)
```

- `project`는 소유권과 이사 준비 단위를, `workspace`는 참여자 권한과 협업을 책임진다.
- `layout`은 유효한 `floorplan`을 기준으로 배치안을 만들고 `furniture`의 치수/수량을 공개 서비스로 조회한다.
- `chat`은 현재 사용자에게 허용된 평면도와 배치만 조회한다. 배치 검증과 저장 규칙은 `layout`에 남긴다.
- `preference` 결과를 추천이나 챗봇 컨텍스트에 쓰는 방식은 MIBT 상세가 정해진 뒤 결정한다.
- 확장 단계에서 `moving`, `disposal`, `quote`가 추가되어도 MVP 도메인의 저장소를 직접 참조하지 않는다.

## 5. 확인 대기

- 인증의 장기 토큰 전략. 2단계에서는 카카오 OAuth2와 Spring Security 서버 세션을 적용함
- 공동 편집의 동시 수정 충돌 처리 방식
- MIBT 채점과 결과 유형
- AI 대화 저장 여부와 보존 기간
- S3 파일 보존/삭제, 개인 정보와 업로드 제한
- 가구 모델 공급자와 라이선스
