# API 명세

## 확인 상태

2026-12-09 공개 Notion의 `API 명세서` 페이지를 직접 확인했으나 제목 외 본문이 비어 있었다. 따라서 HTTP 메서드, 경로, 인증, 요청·응답 필드, 상태 코드와 오류 예시는 원문에서 확인할 수 없으며 이 문서에서 추정해 채우지 않는다.

- 원문: [API 명세서](https://quaint-talk-6c5.notion.site/4102205acd88806eba0fdeff719ff94e)
- 적용 상태: 미작성/팀 확인 필요
- Swagger 의존성은 초기 프로젝트에 포함되어 있지만 현재 업무 API 계약을 의미하지 않는다.

## 초기 공통 응답 계약

업무 API의 세부 필드는 미정이지만 초기 하네스에서는 성공 여부와 결과 또는 오류를 다음 공통 외피로 반환한다. `data`와 `error` 중 값이 없는 필드는 JSON에서 생략한다.

```json
{
  "success": true,
  "data": {}
}
```

```json
{
  "success": false,
  "error": {
    "code": "COMMON_400",
    "message": "잘못된 요청입니다."
  }
}
```

도메인 API를 확정할 때 오류 코드와 메시지, 필요한 상세 필드를 이 문서에 추가하고 Backend·Frontend 계약 테스트를 함께 갱신한다.

## API 구현 전 필수 결정

각 API는 구현 전에 다음 형식으로 이 문서와 Notion 원문을 함께 갱신한다.

| 항목 | 필수 내용 |
| --- | --- |
| 식별 | 기능 ID/REQ ID, HTTP 메서드, `/api/...` 경로 |
| 인증·권한 | 비회원/회원/소유자/EDITOR/VIEWER, JWT·세션 방식 |
| 요청 | path/query/header/body 필드, 타입, 필수 여부, 제약, 예시 |
| 응답 | 상태별 HTTP 코드, 필드, 타입, NULL 여부, 예시 |
| 오류 | 안정적인 오류 코드, 사용자 메시지, 상세 필드, 복구 방법 |
| 멱등·동시성 | 재시도 키, 객체/배치 버전, 충돌 응답 |
| 영향 | Backend DTO/테스트, Frontend 타입·호출·상태 처리 |

## 문서 간 미확정 계약

- 인증은 이메일/비밀번호, Google/Kakao OAuth2, JWT가 서로 다른 문서에 적혀 있다.
- 도메인별 오류 코드와 상태 코드는 미정이며 위 초기 공통 응답 외피를 기반으로 확정해야 한다.
- AI 대화의 인증·보존 범위는 미정이다. 공유 링크의 비회원 접근과 협업자 초대는 아래 계약으로 확정했다.
- ERD의 `row_version`은 HTTP 전달 위치와 충돌 응답 형식이 미정이다. 워크스페이스 배치는 아래 공동 편집 계약을 따르며 `row_version`을 쓰지 않는다.

## 3단계 프로젝트 관리 계약

### 적용 결정

- `move_project` 한 건이 이사 준비 프로젝트이자 1:1 워크스페이스다. 별도 워크스페이스 테이블을 만들지 않으며 모든 응답의 `workspaceId`는 프로젝트 `id`와 같다.
- 소유자는 `move_project.owner_id`, 참여자는 `project_member`에 기록한다. 소유자를 멤버 테이블에 중복 저장하지 않는다.
- OWNER만 프로젝트 이름·이사 예정일·주소를 수정하고 프로젝트를 삭제할 수 있다. EDITOR와 VIEWER는 목록·상세 조회와 워크스페이스 진입만 가능하다.
- 프로젝트 삭제는 `deleted_at` 소프트 삭제다. 워크스페이스 자식 데이터는 보존하지만 같은 트랜잭션에서 해당 프로젝트의 모든 미폐기 공유 링크를 폐기한다.
- 생성 요청의 `createKey`는 UUID이며 `(owner_id, create_key)`로 중복 생성을 막는다. 같은 소유자가 같은 키로 재시도하면 기존 프로젝트를 반환한다. 삭제된 프로젝트의 키를 재사용하면 `409 PROJECT_409`다.
- 목록은 최근 수정 시각, 프로젝트 ID 내림차순으로 정렬한다. `page`는 0부터, `size`는 1~100이며 기본값은 20이다.

### API 목록

| 기능 | 메서드·경로 | 권한 | 성공 |
| --- | --- | --- | --- |
| 프로젝트 생성 | `POST /api/projects` | 가입 완료 회원 | `200`, 생성 또는 같은 키의 기존 프로젝트 |
| 소유·참여 목록 | `GET /api/projects?page=0&size=20` | 가입 완료 회원 | `200`, 페이징 목록 |
| 프로젝트 상세 | `GET /api/projects/{projectId}` | OWNER/EDITOR/VIEWER | `200`, 프로젝트 상세 |
| 프로젝트 수정 | `PUT /api/projects/{projectId}` | OWNER | `200`, 수정된 프로젝트 |
| 프로젝트 삭제 | `DELETE /api/projects/{projectId}` | OWNER | `200`, `data` 없음 |

모든 보호 API는 Bearer Access Token을 사용한다. 상태 변경 요청은 `X-XSRF-TOKEN` 헤더가 필요하다. 요청 본문으로 `ownerId`, `creatorId`, `workspaceId`를 받지 않는다.

### 생성·수정 요청

```json
{
  "name": "우리 집 이사",
  "moveDate": "2027-02-20",
  "address": "서울시 마포구",
  "createKey": "0a69ef43-a2c5-46e1-bb98-6e7eb5310c64"
}
```

`name`은 앞뒤 공백을 제거한 뒤 1~100자여야 한다. `moveDate`와 `address`는 선택 입력이며 생략 또는 `null`이면 저장하지 않는다. 날짜를 입력할 경우 MySQL `DATE` 범위인 1000-01-01~9999-12-31의 한국 현지 날짜여야 하고, 주소는 공백 제거 후 255자 이하여야 한다. 범위 밖 값은 `400 COMMON_400`이다. `createKey`는 버전 제한 없는 표준 8-4-4-4-12 UUID 문자열(UUIDv7 포함)이다. 수정은 `name`, `moveDate`, `address`만 받으며 생략한 선택 필드는 `null`로 지운다. 평면도 파일은 이 API에 포함되지 않고 워크스페이스 편집기에서 등록한다. 서버 프로젝트의 평면도 이미지는 아래 평면도 이미지 계약을 따른다.

### 프로젝트 응답

```json
{
  "success": true,
  "data": {
    "id": 31,
    "workspaceId": 31,
    "name": "우리 집 이사",
    "moveDate": "2027-02-20",
    "address": "서울시 마포구",
    "role": "OWNER",
    "owner": { "id": 7, "displayName": "나이사" },
    "participantCount": 0,
    "createdAt": "2026-12-10T09:30:00",
    "updatedAt": "2026-12-10T09:30:00"
  }
}
```

목록의 `data`는 `content`, `page`, `size`, `totalElements`, `totalPages`를 포함하고 `content`의 각 항목은 위 프로젝트 응답과 같다. 한 사용자가 소유자이면서 잘못된 멤버십 행이 있더라도 목록에는 한 번만 나타난다.

### 프로젝트 오류

| HTTP | 코드 | 조건 |
| --- | --- | --- |
| `400` | `COMMON_400` | 유효하지 않은 이름·날짜·UUID·페이징 값 |
| `401` | `COMMON_401` | 비로그인·만료 또는 유효하지 않은 Access Token |
| `403` | `USER_403` | 가입 미완료 회원 |
| `403` | `PROJECT_403` | 비참여자 조회 또는 OWNER가 아닌 수정·삭제 |
| `404` | `PROJECT_404` | 없거나 삭제된 프로젝트 |
| `409` | `PROJECT_409` | 삭제된 프로젝트의 생성 키 재사용 |

## 평면도 이미지 계약

### 적용 결정

- 함께 편집하는 워크스페이스(서버 프로젝트)의 평면도 이미지는 서버에 저장한다. 이 브라우저에만 있는 워크스페이스는 브라우저(IndexedDB)에 둔다. 화면은 서버 이미지도 브라우저에 한 벌 두고, 브라우저에 없을 때만 서버에서 받는다.
- 페이지의 `floorPlan.imageId`(화면이 만든 UUID)가 이미지 ID다. 평면도의 크기와 구조는 공동 편집으로 저장하고, 이 API는 이미지 파일만 다룬다. 원문 ERD의 `floor_plan`은 만들지 않았다([ERD](06_ERD.md)).
- 같은 이미지 ID로 다시 올리면 내용이 같을 때 처음 저장한 것을 돌려준다(재시도 안전). 내용이 다르면 `409`다. 동시에 같은 ID로 올려도 파일은 하나만 남는다.
- 형식은 확장자나 `Content-Type`이 아니라 **파일 내용**으로 판단한다. PNG·JPEG의 시작 표시, 끝 표시(끝에서 64KB 안), 이미지 머리말의 가로·세로를 확인한다. 끝 표시가 없으면 내려받다 끊긴 파일로 보고 받지 않는다. 이미지를 통째로 풀지 않으므로 큰 이미지로 서버 메모리를 채울 수 없다.
- 최대 10MB, 가로·세로 각각 10,000픽셀 이하다. 서버는 본문을 10MB까지만 읽고 넘으면 멈춘다.
- 평면도를 바꾸거나 페이지를 지워도 이미지를 바로 지우지 않는다. 버전 기록이 예전 이미지를 가리킬 수 있기 때문이다.
- 매일 04:30(서버 시간)에 쓰지 않는 이미지를 지운다. 지금 페이지와 남아 있는 모든 버전 기록이 가리키지 않고, 올린 지 24시간이 지난 이미지가 대상이다. 화면은 이미지를 올린 뒤 페이지에 등록하므로 막 올린 이미지는 남긴다. 같은 이미지를 다시 올리면 올린 시각을 새로 센다. 프로젝트마다 편집과 같은 잠금을 잡고 참조를 다시 확인한 뒤 고른 행(같은 파일·올린 시각)만 지우고, 커밋한 뒤 파일을 지운다. 버전을 복원할 때는 화면이 그 버전의 평면도를 이 브라우저의 사본에서 먼저 다시 올린다. 지운 이미지는 `404`다.
- 파일은 서버 디스크(`naisa.storage.local-dir`, 환경 변수 `FILE_STORAGE_DIR`)에 둔다. Docker에서는 `file-data` 볼륨에 둔다. 클라우드 저장소(S3·OCI)는 원문 문서끼리 정해지지 않아, 저장소를 `FileStorage`로 분리해 두고 구현은 서버 디스크 하나만 있다.
- Docker의 nginx는 이 경로만 본문 상한을 11MB로 늘렸다(기본 1MB).

### API 목록

| 기능 | 메서드·경로 | 권한 | 성공 |
| --- | --- | --- | --- |
| 이미지 올리기 | `PUT /api/projects/{projectId}/floor-plan-images/{imageId}` | OWNER/EDITOR | `200`, 이미지 정보 |
| 이미지 받기 | `GET /api/projects/{projectId}/floor-plan-images/{imageId}` | OWNER/EDITOR/VIEWER | `200`, 이미지 파일 |

- 올리기의 본문은 **이미지 파일 그대로**다(멀티파트가 아니다). `Content-Type`은 `image/png`·`image/jpeg`를 권하지만 판단에는 쓰지 않는다. CSRF 헤더(`X-XSRF-TOKEN`)가 필요하다.
- 받기는 `Content-Type`(`image/png`·`image/jpeg`), `ETag`(SHA-256), `Cache-Control: no-cache, private`을 준다. 브라우저는 저장해 두되 쓸 때마다 `If-None-Match`로 다시 확인하고, 같으면 `304`다. 304도 참여자 확인을 거친 뒤에만 준다(같은 브라우저에서 계정을 바꾸면 403).

### 응답

```json
// PUT 응답의 data
{ "imageId": "4f8d6f6e-0b1c-4a5e-9d6b-2f0e8c1a7b3c", "mimeType": "image/png", "sizeBytes": 482113, "width": 2480, "height": 1754 }
```

### 평면도 이미지 오류

| HTTP | 코드 | 조건 |
| --- | --- | --- |
| `400` | `FLOOR_PLAN_400` | PNG·JPEG가 아님, 빈 파일, 끝이 잘린 파일, 읽을 수 없는 머리말, 한 변이 10,000픽셀 초과 |
| `403` | `PROJECT_403` | 비참여자, 또는 VIEWER의 올리기 |
| `404` | `FLOOR_PLAN_404` | UUID가 아닌 이미지 ID, 없거나 다른 프로젝트의 이미지, 저장소에서 파일이 사라짐 |
| `409` | `FLOOR_PLAN_409` | 같은 이미지 ID에 내용이 다른 이미지가 이미 있음 |
| `413` | `FLOOR_PLAN_413` | 10MB 초과 |

## 사진 가구 분석 계약 (#112)

### 적용 결정

- 사진 한 장에서 가구 **사양**(종류·폭·깊이·높이·색 단계·확신도)만 읽는다. 3D는 화면의 파라메트릭 모델이 만들어 모든 가구가 같은 디자인 언어로 나온다. 메시를 만들지 않는다.
- **비동기 작업**이다. 요청은 `202 Accepted`와 작업(`Location` 헤더)을 바로 돌려주고, 화면은 작업이 `DONE`·`FAILED`가 될 때까지 다시 묻는다(0.6초에서 시작해 1.5배씩, 최대 2초 간격, 120초까지).
- 본문은 **사진 파일 그대로**다(평면도 이미지처럼 멀티파트가 아니다). PNG·JPEG만 받고, 형식은 파일 내용으로 판단한다. 최대 10MB, 5,000만 화소다. 화소 수는 이미지를 풀기 전에 머리말로 확인한다.
- **사진 처리**: 서버는 긴 변 512px JPEG로 다시 인코딩해 AI에 보낸다. 이때 EXIF(위치·기기 정보)가 모두 빠진다. **원본도, 줄인 사진도 저장하지 않는다.** 다시 인코딩한 사진의 SHA-256만 남긴다.
- **결과 재사용**: 같은 해시·같은 프롬프트 버전으로 끝난 결과가 있으면 AI를 부르지 않고 바로 `DONE`(`cached: true`)을 돌려준다. 프로젝트가 달라도 재사용한다(사진이 아니라 사양만 공유된다).
- **한도**: 사용자마다 최근 24시간에 AI 호출 20회(`FURNITURE_SCAN_DAILY_LIMIT`). 재사용한 결과와 AI를 부르지 않고 끝난 작업(대기열 거절, 시작 전 정리)은 세지 않는다. 검사와 예약은 사용자 행을 잠근 한 트랜잭션에서 해 동시 요청도 한도를 넘지 못한다.
- **동시 처리**: 동시 2개, 대기열 8개(설정 가능). 대기열이 차면 기다리게 하지 않고 바로 `503`이다.
- **다시 묻기**: AI 답이 형식에 맞지 않거나(스키마 검사 실패) 시간 초과·공급자 5xx·429이면 한 번 더 묻는다(500ms 뒤). 그 밖의 오류는 바로 `FAILED`다.
- **멈춘 작업 정리**: 5분 넘게 끝나지 않은 작업과, 서버를 다시 켰을 때 남아 있던 작업은 `FAILED`("사진을 다시 올려 주세요")로 바꾼다. 작업은 상태 조건(`PENDING` → `PROCESSING` → `DONE`·`FAILED`)으로만 바꿔, 정리된 작업을 늦게 끝난 처리가 되살리지 못한다.
- AI 키가 없으면 `503 AI_503`이다. 단, 재사용할 결과가 있으면 키 없이도 돌려준다.

### API 목록

| 기능 | 메서드·경로 | 권한 | 성공 |
| --- | --- | --- | --- |
| 분석 요청 | `POST /api/projects/{projectId}/furniture-scans` | OWNER/EDITOR | `202`, 작업, `Location` |
| 작업 조회 | `GET /api/projects/{projectId}/furniture-scans/{scanId}` | OWNER/EDITOR/VIEWER | `200`, 작업 |

요청에는 CSRF 헤더(`X-XSRF-TOKEN`)가 필요하다. Docker의 nginx는 이 경로의 본문 상한을 11MB로 늘렸다.

### 응답

```json
// data
{ "id": 31, "status": "DONE", "cached": false, "error": null,
  "spec": { "furniture": true, "kind": "sofa", "width": 2100, "depth": 900, "height": 850,
            "tone": "gray", "confidence": "high" } }
```

- `status`: `PENDING`·`PROCESSING`·`DONE`·`FAILED`. `spec`은 `DONE`일 때만 있고, `error`는 `FAILED`일 때 사용자에게 보일 문장이다.
- `spec.kind`는 가구 카탈로그 종류, `tone`은 `white`·`ivory`·`beige`·`lightwood`·`wood`·`darkwood`·`gray`·`charcoal`·`black`·`green`·`blue`·`pink` 중 하나다. 폭·깊이는 100~4,000mm, 높이는 5~2,500mm 정수다.
- `furniture: false`면 가구 사진이 아니라는 뜻이다. 나머지 값은 상자 기본값이므로 화면이 사용자에게 직접 고르게 한다.
- 화면은 결과를 고친 뒤 배치에 넣는다. 가구의 `tone`은 페이지에 선택 값으로 저장된다([ERD](06_ERD.md)).

### 사진 가구 분석 오류

| HTTP | 코드 | 조건 |
| --- | --- | --- |
| `400` | `FURNITURE_SCAN_400` | PNG·JPEG가 아님, 빈 파일, 손상된 파일, 5,000만 화소 초과 |
| `403` | `PROJECT_403` | 비참여자, 또는 VIEWER의 요청 |
| `404` | `FURNITURE_SCAN_404` | 없거나 다른 프로젝트의 작업 |
| `413` | `FURNITURE_SCAN_413` | 10MB 초과 |
| `429` | `FURNITURE_SCAN_429` | 24시간 한도 초과 |
| `503` | `FURNITURE_SCAN_503` | 대기열이 참 |
| `503` | `AI_503` | AI 키가 설정되지 않음 |

## 평면도 인식 계약 (#122)

평면도 이미지 한 장에서 방·문·창과 축척 기준선을 읽어, 화면이 바로 2D·3D를 만들게 한다. 결과는 사용자가 고치거나 다시 인식한다. 흐름·처리·한도 규칙은 사진 가구 분석과 같고, 다른 점만 적는다.

- **이미지**: 긴 변 **1024px** JPEG로 다시 인코딩한다(문·창의 얇은 선이 512px에서는 뭉개진다). AI에는 `detail: high`(`FLOOR_PLAN_SCAN_IMAGE_DETAIL`, `low`로 낮출 수 있음)로 한 장만 보낸다. 원본·줄인 이미지는 저장하지 않는다.
- **재사용과 다시 인식**: 처음 요청은 같은 해시·프롬프트 버전의 결과를 재사용한다(`cached: true`, 한도에 세지 않음). `fresh=true` 또는 `hint`가 있으면 재사용하지 않고 AI를 새로 부른다.
- **hint**: 다시 인식할 때 덧붙이는 사용자 메모(제어 문자 제거 후 100자 이하). 지시문 뒤에 사용자 글로만 붙이고 저장하지 않는다.
- **한도**: 사용자마다 최근 24시간에 10회(`FLOOR_PLAN_SCAN_DAILY_LIMIT`). GMS 토큰 한도를 아끼려고 가구 분석보다 낮다. 동시 2개·대기열 8개, AI 응답은 90초까지 기다린다.
- **다시 묻기**: 모양이 틀린 답(필드·타입)과 일시 오류만 한 번 더 묻는다. 범위를 조금 벗어난 값(이미지 밖 좌표, 뒤집힌 구간, 긴 이름, 너무 작은 방·문)은 다시 묻지 않고 서버가 고치거나 그 항목만 버린다. 다시 물으면 이미지 토큰을 또 쓰기 때문이다.
- 화면은 작업을 240초까지 기다린다.

| 기능 | 메서드·경로 | 권한 | 성공 |
| --- | --- | --- | --- |
| 인식 요청 | `POST /api/projects/{projectId}/floor-plan-scans?fresh=&hint=` | OWNER/EDITOR | `202`, 작업, `Location` |
| 작업 조회 | `GET /api/projects/{projectId}/floor-plan-scans/{scanId}` | OWNER/EDITOR/VIEWER | `200`, 작업 |

본문은 이미지 파일 그대로이고 CSRF 헤더가 필요하다. nginx 본문 상한은 가구 분석과 같이 11MB다.

```json
// data
{ "id": 7, "status": "DONE", "cached": false, "error": null,
  "layout": { "plan": true,
    "scale": { "x1": 120, "y1": 640, "x2": 168, "y2": 640, "mm": 900 },
    "rooms": [ { "name": "거실", "x": 400, "y": 300, "w": 210, "h": 390,
                 "space": 1,
                 "openings": [ { "type": "window", "wall": "south", "from": 430, "to": 570, "hinge": "start", "swing": "in", "door": "swing" } ] } ] } }
```

- 좌표는 이미지 기준 **0~1000 정수**(x 왼쪽→오른쪽, y 위→아래, 벽 중심선)다. 방은 축에 나란한 직사각형이고 최대 20개, 방마다 문·창 최대 10개다.
- `openings[].from`·`to`는 벽을 따라 잰 좌표다(위·아래 벽은 x, 왼쪽·오른쪽 벽은 y). 방 사이 문은 한쪽 방에만 있다.
- `openings[].hinge`는 문 경첩이 `from` 쪽(`start`)인지 `to` 쪽(`end`)인지, `swing`은 그 방 안(`in`)·밖(`out`)으로 열리는지다(#127, 프롬프트 v2). 창·미닫이·개구부는 `start`·`in`이다. 값이 틀리면 다시 묻지 않고 `start`·`in`으로 쓴다.
- `openings[].door`는 문 종류(`swing` 여닫이·`double` 양여닫이·`sliding` 미닫이·`folding` 접이문·`open` 문 없는 출입구)다(#190). 미닫이의 `hinge`는 밀려 가는 쪽이다. 창은 `swing`이다. 값이 틀리면 `swing`으로 쓴다. 프롬프트 v3(#199)부터 1/4 원호가 그려진 문만 `swing`으로 보고, 원호 없이 벽을 따라 그린 판·선은 `sliding`으로 읽게 한다. 화면은 1.3m보다 넓은 `swing`을 `sliding`으로 바꾼다.
- `rooms[].space`는 ㄱ자·트인 거실처럼 한 공간을 나눈 사각형끼리 같은 1 이상의 번호(최대 20)이고, 나누지 않은 방은 0이다(#190). 화면은 같은 번호끼리 맞닿은 방을 `openTo`로 이어 경계에 벽을 세우지 않는다. 없거나 틀리면 0이다. 프롬프트 v3(#199)부터 두 방 사이에 벽선이 그려져 있지 않으면 이름이 달라도(거실·주방·복도) 같은 번호를 주게 한다. 화면은 번호와 상관없이 맞닿은 거실·주방·식당·복도 사이에 문이 없으면 잇는다. 프롬프트 버전이 바뀌면 같은 이미지라도 예전 인식 결과를 재사용하지 않는다.
- `scale`은 실제 길이(`mm`, 300~50,000)를 아는 선분이다. 치수 글자 → 문 폭(실내문 900mm) → 침실 긴 변 3,300mm 순으로 고른다. 화면은 이 선을 기준 길이 단계에 그대로 보여 고치게 한다.
- `plan: false`면 평면도가 아니라는 뜻이고 `rooms`는 비어 있다.
- mm 변환, 벽 두께 맞춤(중심선에서 60mm씩 안쪽), 어긋난 경계 맞춤은 화면이 한다.

| HTTP | 코드 | 조건 |
| --- | --- | --- |
| `400` | `FLOOR_PLAN_SCAN_400` | PNG·JPEG가 아님, 빈 파일, 손상된 파일, 5,000만 화소 초과 |
| `400` | `FLOOR_PLAN_SCAN_400_HINT` | `hint`가 100자 초과 |
| `403` | `PROJECT_403` | 비참여자, 또는 VIEWER의 요청 |
| `404` | `FLOOR_PLAN_SCAN_404` | 없거나 다른 프로젝트의 작업 |
| `413` | `FLOOR_PLAN_SCAN_413` | 10MB 초과 |
| `429` | `FLOOR_PLAN_SCAN_429` | 24시간 한도 초과 |
| `503` | `FLOOR_PLAN_SCAN_503` | 대기열이 참 |
| `503` | `AI_503` | AI 키가 설정되지 않음 |

## 협업자 초대·참여자 계약

### 적용 결정

- 협업자는 이메일이 아니라 **초대 링크**로 초대한다. 메일 발송 기능이 없고, 카카오 로그인이라 이메일이 없는 회원이 많기 때문이다. 원문 ERD의 이메일 초대(`project_invite`)와 다르다.
- 초대 링크는 프로젝트마다 하나다. 소유자가 링크를 받은 사람의 역할(`EDITOR`/`VIEWER`)과 비밀번호 사용 여부를 정한다.
  - **링크 초대**: 링크를 연 회원이 `참여하기`를 누르면 바로 참여한다.
  - **링크 초대 + 비밀번호**: 숫자 4자리 비밀번호를 맞혀야 참여한다. 참여하기 전에는 워크스페이스 이름을 보여 주지 않는다.
- 링크 주소는 `/invite/{code}`다. `code`는 128비트 난수를 패딩 없는 base64url로 쓴 22자다. 소유자가 언제든 다시 복사할 수 있게 코드는 그대로 저장하고, 비밀번호는 BCrypt 해시만 저장한다.
- `새 링크로 바꾸기`는 코드만 바꾸고 역할·비밀번호는 유지한다. 예전 링크와 끈 링크, 삭제한 프로젝트의 링크는 `404 INVITE_404`다. 링크에 만료 시각은 두지 않는다.
- 이미 참여한 사람(소유자 포함)이 링크로 다시 들어오면 역할을 바꾸지 않고 지금 역할을 돌려준다.
- 비밀번호는 사람마다 15분 안에 5번까지 시도할 수 있다. 5번째에 틀리면 15분 동안 잠근다(`429 INVITE_429`). 시도 횟수는 비밀번호를 확인하기 전에 먼저 세고 바로 저장하므로, 동시에 여러 번 보내도 제한을 넘지 못한다. 형식이 틀린 값(숫자 4자리가 아님)은 세지 않고 `400`이다. 소유자가 비밀번호를 바꾸면 그 프로젝트의 시도 기록과 잠금을 지운다.
- 참여자 목록은 참여자 누구나 본다. 역할 변경과 내보내기는 소유자만 하고, 참여자는 자기 자신만 뺄 수 있다(나가기). 소유자는 바꾸거나 내보낼 수 없다.
- 역할을 바꾸거나 내보내면 저장이 끝난 직후 그 프로젝트의 공동 편집 연결을 다시 확인한다. 권한이 달라진 연결은 `4403`으로 닫혀, 새 역할로 다시 연결하거나 접근 불가 안내를 받는다.

### API 목록

| 기능 | 메서드·경로 | 권한 | 성공 |
| --- | --- | --- | --- |
| 참여자 목록 | `GET /api/projects/{projectId}/members` | OWNER/EDITOR/VIEWER | `200`, 소유자가 맨 앞이고 나머지는 참여 순 |
| 역할 변경 | `PATCH /api/projects/{projectId}/members/{userId}` | OWNER | `200`, 바뀐 참여자 목록 |
| 내보내기·나가기 | `DELETE /api/projects/{projectId}/members/{userId}` | OWNER, 또는 본인 | `200`, `data` 없음 |
| 초대 링크 조회 | `GET /api/projects/{projectId}/invite-link` | OWNER | `200`, 링크가 없으면 `data` 없음 |
| 초대 링크 만들기·설정 | `PUT /api/projects/{projectId}/invite-link` | OWNER | `200`, 링크 |
| 새 링크로 바꾸기 | `POST /api/projects/{projectId}/invite-link/code` | OWNER | `200`, 링크 |
| 링크 끄기 | `DELETE /api/projects/{projectId}/invite-link` | OWNER | `200`, `data` 없음 |
| 초대 확인 | `GET /api/invites/{code}` | 가입 완료 회원 | `200`, 초대 내용 |
| 참여하기 | `POST /api/invites/{code}/join` | 가입 완료 회원 | `200`, 참여 결과 |

로그인하지 않은 사람이 `/invite/{code}`를 열면 화면이 로그인으로 보내고, 로그인(과 가입 완료) 뒤 같은 주소로 돌아온다.

### 요청

```json
// PUT /api/projects/{projectId}/invite-link
{ "role": "EDITOR", "passwordRequired": true, "password": "4821" }

// PATCH /api/projects/{projectId}/members/{userId}
{ "role": "VIEWER" }

// POST /api/invites/{code}/join (비밀번호 없는 링크는 빈 객체)
{ "password": "4821" }
```

| 필드 | 규칙 |
| --- | --- |
| `role` | 필수. `EDITOR` 또는 `VIEWER`. `OWNER`는 `400` |
| `passwordRequired` | `false`면 비밀번호를 지운다. 이때 `password`를 보내면 `400` |
| `password` | 숫자 4자리. `passwordRequired`가 `true`인데 비우면 지금 비밀번호를 유지하고, 비밀번호가 아직 없으면 `400` |

### 응답

```json
// 초대 링크
{ "code": "2mU71ZndeU3xEheVNmm6lw", "role": "EDITOR", "passwordRequired": true, "updatedAt": "2026-12-11T06:10:00" }

// 참여자 목록의 한 사람. 소유자는 joinedAt이 없다.
{ "userId": 8, "displayName": "준호", "role": "EDITOR", "joinedAt": "2026-12-11T06:12:00" }

// 초대 확인. 비밀번호 링크는 참여하기 전까지 name이 없다. 이미 참여했으면 joinedRole에 지금 역할이 온다.
{ "projectId": 31, "name": "우리 집 이사", "ownerDisplayName": "민지", "role": "EDITOR", "passwordRequired": false, "joinedRole": null }

// 참여 결과. joined는 이번 요청으로 새로 참여했는지다.
{ "projectId": 31, "role": "EDITOR", "joined": true }
```

### 초대·참여자 오류

| HTTP | 코드 | 조건 |
| --- | --- | --- |
| `400` | `COMMON_400` | 잘못된 역할, 숫자 4자리가 아닌 비밀번호, 비밀번호 없이 비밀번호 방식 |
| `403` | `PROJECT_403` | 비참여자, 또는 OWNER가 아닌 사람의 링크 관리·역할 변경·다른 사람 내보내기 |
| `403` | `INVITE_403` | 틀린 비밀번호. 메시지에 남은 횟수가 있다 |
| `404` | `INVITE_404` | 없거나 바뀌었거나 끈 링크, 삭제한 프로젝트의 링크, 새로 만들 링크가 없음 |
| `404` | `MEMBER_404` | 참여자가 아닌 사람의 역할 변경·내보내기 |
| `409` | `MEMBER_409` | 소유자의 역할 변경·내보내기 |
| `429` | `INVITE_429` | 비밀번호를 5번 틀려 잠김. 메시지에 남은 시간(분)이 있다 |

## 버전 기록 계약

### 적용 결정

- 함께 편집하는 워크스페이스(서버 프로젝트)의 버전 기록은 서버 `layout_version`에 저장한다. 이 브라우저에만 있는 워크스페이스는 지금처럼 브라우저(IndexedDB)에 둔다.
- 버전은 **서버가 가진 그 시점의 배치**(`workspace_document`의 모든 페이지)를 고정한 것이다. 화면은 페이지를 보내지 않는다. 그래서 아직 반영되지 않은 편집이 버전에 섞이거나, 화면이 고친 페이지가 버전으로 남지 않는다. 화면은 버전을 남기기 전에 보낸 편집이 저장되기를 최대 5초 기다리고, 그 안에 저장되지 않으면 버전을 남기지 않고 실패로 알린다.
- 이름을 붙이면 이름 붙인 버전, 이름이 없거나 공백뿐이면 자동 버전이다. 이름은 앞뒤 공백을 지운 뒤 40자 이하다.
- 자동 버전은 마지막 버전 뒤로 바뀐 것이 없으면(`throughSeq`가 같으면) 새로 만들지 않고 마지막 버전을 돌려준다. 프로젝트마다 최근 30개만 남기고 오래된 것부터 지운다. 이름 붙인 버전은 지우지 않으며, 버전 하나가 수 MB일 수 있어 프로젝트마다 100개까지만 저장한다.
- **서버 자동 버전**: 마지막 버전 뒤로 30분이 지난 뒤 첫 편집이 들어오면, 그 편집을 반영하기 전 배치를 자동 버전으로 남긴다. 배치가 바뀐 적이 없으면(편집 순번 0) 남기지 않는다. 화면이 30분마다, 또는 다시 열어 처음 고칠 때 남기던 자동 버전을 서버가 대신 남기므로, 함께 편집할 때 화면은 자동 버전을 따로 만들지 않는다.
- 복원은 지난 버전의 페이지를 편집으로 보내는 것이다. 복원하기 전에 지금 배치를 자동 버전으로 남긴다.
- 서버로 옮기기 전 이 브라우저에 남긴 버전은 서버로 올리지 않는다. 화면은 이 버전을 서버 버전과 함께 시간순으로 보여 주고 `이 브라우저` 표시를 붙인다.
- 버전은 만든 뒤 바꾸지 않는다. 배치도 공유 링크(`share_link`, B 담당)는 `(project_id, id)` 복합 FK로 버전을 가리킨다. 공유 링크가 생기면 공유한 자동 버전은 위의 30개 정리에서 빼야 한다.

### API 목록

| 기능 | 메서드·경로 | 권한 | 성공 |
| --- | --- | --- | --- |
| 버전 목록 | `GET /api/projects/{projectId}/versions` | OWNER/EDITOR/VIEWER | `200`, 최근 버전부터. 페이지는 없다 |
| 버전 하나 | `GET /api/projects/{projectId}/versions/{versionId}` | OWNER/EDITOR/VIEWER | `200`, 버전과 페이지 |
| 버전 남기기 | `POST /api/projects/{projectId}/versions` | OWNER/EDITOR | `200`, 남긴 버전(또는 바뀐 것이 없을 때 마지막 버전) |

### 요청

```json
// POST /api/projects/{projectId}/versions. 본문이 없거나 name이 없으면 자동 버전
{ "name": "소파 큰 안" }
```

### 응답

```json
// 버전 목록의 한 항목. 자동 버전은 name이 null이다.
{
  "id": 12,
  "versionNo": 3,
  "name": "소파 큰 안",
  "throughSeq": 40,
  "pageCount": 2,
  "savedBy": { "id": 7, "displayName": "민지" },
  "createdAt": "2026-12-11T06:44:33.120"
}

// 버전 하나. pages는 공동 편집의 pages와 같은 형식이다.
{ "version": { "id": 12, "versionNo": 3, "name": "소파 큰 안", "...": "..." }, "pages": [] }
```

- `versionNo`는 프로젝트 안에서 1부터 늘어난다. 자동 버전을 지워도 번호를 다시 쓰지 않는다.
- `throughSeq`는 이 버전에 반영된 마지막 편집 순번이다.
- 자동 버전의 `savedBy`는 버전을 남기게 한 편집이나 요청을 보낸 사람이다.
- 다른 API처럼 시각은 시간대 표시 없는 UTC다. 화면은 `Z`를 붙여 읽는다.

### 버전 오류

| HTTP | 코드 | 조건 |
| --- | --- | --- |
| `400` | `COMMON_400` | 40자를 넘는 이름 |
| `403` | `PROJECT_403` | 비참여자, 또는 VIEWER의 버전 남기기 |
| `404` | `PROJECT_404` | 없거나 삭제된 프로젝트 |
| `404` | `VERSION_404` | 없거나 다른 프로젝트의 버전, 정리돼 지워진 자동 버전 |
| `409` | `VERSION_409` | 이름 붙인 버전이 이미 100개 |

## 배치도 공유 계약

### 적용 결정

- 공유 대상은 발급 요청의 `versionId`가 가리키는 불변 `layout_version`이다. 이후 워크스페이스 편집은 기존 링크에 반영되지 않는다.
- 링크 관리는 워크스페이스 OWNER만 할 수 있다. 공개 조회만 비회원에게 허용하며 편집·저장·내부 프로젝트 API 권한을 부여하지 않는다.
- 토큰은 32바이트 암호학적 난수의 base64url(패딩 없음, 43자)이고 원문은 발급·재발급 성공 응답에서 한 번만 반환한다. DB에는 SHA-256 16진 해시만 저장하고 원문을 로그에 남기지 않는다.
- 기본 유효기간은 `SHARE_DEFAULT_TTL`(기본 7일), 최대값은 `SHARE_MAX_TTL`(기본 30일)이다. API의 선택 범위는 1~30일이다.
- 발급·폐기·재발급·프로젝트 삭제는 프로젝트 행을 먼저 잠가 프로젝트 단위로 직렬화한다. 발급은 실제 유효 링크 전체를 기준으로 중복을 거절하고, 폐기·재발급은 과거 데이터에 중복 활성 링크가 있어도 모든 미폐기 링크를 회수한다.
- 재발급은 기존 행들을 폐기한 뒤 새 행을 같은 트랜잭션에서 삽입한다. 이미 폐기된 링크도 같은 저장 버전으로 재발급할 수 있다. 만료·폐기된 링크의 공개 응답에는 배치 데이터가 없다.
- 프로젝트 삭제 시 모든 미폐기 링크를 폐기하며, 공개 저장본 조회도 `deleted_at IS NULL`을 확인한다. 이후 복구 기능이 추가돼도 삭제 전에 발급한 링크는 자동 활성화되지 않는다.
- 공개 GET은 로그인 JWT 인증 필터를 건너뛰고 공유 토큰만 검증한다. 브라우저에 잘못된 로그인 JWT가 남아 있어도 유효한 공유 링크 조회에는 영향을 주지 않는다.
- 공개 성공·오류 응답은 `Cache-Control: no-store`, `Pragma: no-cache`, `Referrer-Policy: no-referrer`를 사용한다.
- 공개 페이지는 좌표 원점이 왼쪽 위, +X 오른쪽, +Z 아래, 단위 mm다. 가구 좌표는 중심점이고 회전은 위에서 보아 시계 방향이며 0°의 정면은 +Z다.

### API 목록

| 기능 | 메서드·경로 | 권한 | 성공 |
| --- | --- | --- | --- |
| 최신 공유 상태 | `GET /api/projects/{projectId}/layout-shares/latest` | OWNER | `200`, 링크가 없으면 `data: null`; 토큰·URL 없음 |
| 링크 발급 | `POST /api/projects/{projectId}/layout-shares` | OWNER | `200`, 토큰과 공개 URL을 한 번 반환 |
| 링크 폐기 | `DELETE /api/projects/{projectId}/layout-shares/{shareId}` | OWNER | `200` |
| 링크 재발급 | `POST /api/projects/{projectId}/layout-shares/{shareId}/reissue` | OWNER | `200`, 새 토큰과 공개 URL을 한 번 반환 |
| 공개 배치 조회 | `GET /api/public/layout-shares/{token}` | 비회원 허용 | `200`, 공개 배치와 방별 가이드. 방의 `openings[]`에는 `hinge`·`swing`(정하지 않은 문은 `null`)과 `doorType`(여닫이로 두었거나 창이면 `null`, #190)이, 방에는 `openTo`(벽 없이 이어진 옆방 ID, 없으면 빈 배열, #190)가 있다(#127). |

### 관리 요청·응답

```json
// POST /api/projects/7/layout-shares
{ "versionId": 12, "expiresInDays": 7 }

// 발급·재발급 성공의 data. token과 url은 이후 상태 조회에서 반환하지 않는다.
{
  "id": 31,
  "projectId": 7,
  "versionId": 12,
  "state": "ACTIVE",
  "expiresAt": "2026-12-21T01:00:00",
  "createdAt": "2026-12-14T01:00:00",
  "token": "43자-base64url-token",
  "url": "https://서비스주소/shared/layouts/43자-base64url-token"
}
```

재발급 본문은 선택이며 `{ "expiresInDays": 3 }` 형식이다. 본문 또는 값이 없으면 기본 유효기간을 쓴다. 최신 상태의 `state`는 `ACTIVE`, `EXPIRED`, `REVOKED`다.

### 공개 응답

```json
{
  "version": { "id": 12, "versionNo": 3, "createdAt": "2026-12-14T00:30:00" },
  "expiresAt": "2026-12-21T01:00:00",
  "coordinateSystem": {
    "origin": "TOP_LEFT", "positiveX": "RIGHT", "positiveZ": "DOWN",
    "unit": "MM", "rotation": "CLOCKWISE"
  },
  "pages": [{
    "id": "page-1", "name": "거실안", "wallpaper": "ivory",
    "floorPlan": { "width": 8000, "depth": 6000 },
    "rooms": [], "furniture": []
  }],
  "guides": [{
    "pageId": "page-1", "pageName": "거실안",
    "rooms": [{
      "roomId": "room-1", "roomName": "거실",
      "furniture": [{
        "id": "sofa-1", "number": 1, "name": "소파", "x": 1600, "z": 1200,
        "offsetFromLeft": 1500, "offsetFromTop": 1000,
        "rotationDegrees": 90, "facing": "왼쪽(-X)"
      }]
    }]
  }]
}
```

- 공개 `pages`는 렌더링에 필요한 페이지·방·문/창·가구 필드만 포함한다. 가구의 `tone`(사진으로 읽은 실물 색)은 있을 때만 담고, 없으면 화면이 상태 색으로 그린다. `floorPlan`은 실제 폭·깊이만 포함하고 원본 이미지 ID·저장 경로를 제외한다.
- 저장자, 회원, 주소, 내부 메모와 다른 배치도 정보는 포함하지 않는다. 방 중심점 안에 없는 가구는 `roomId: null`, `roomName: "방 미지정"`으로 묶고 방 기준 offset은 `null`이다.

### 공유 오류

| HTTP | 코드 | 조건·복구 |
| --- | --- | --- |
| `400` | `COMMON_400` | 요청 필드·1~30일 범위 위반 |
| `400` | `SHARE_400` | 서버 설정의 최대 유효기간 위반 |
| `403` | `PROJECT_403` | OWNER가 아닌 사용자의 발급·상태 조회·폐기·재발급 |
| `404` | `VERSION_404` | 발급 대상 버전이 없거나 다른 프로젝트에 속함 |
| `404` | `SHARE_404` | 공유 관리 ID·공개 토큰이 없거나 형식이 잘못됨, 또는 공유 대상 프로젝트가 삭제됨 |
| `409` | `SHARE_409` | 유효한 기존 링크가 있어 새 발급 대신 재발급 필요 |
| `410` | `SHARE_EXPIRED` | 공개 링크 만료. 배치 데이터 없음 |
| `410` | `SHARE_REVOKED` | 폐기된 공개 링크 조회 또는 활성 링크의 중복 폐기. 배치 데이터 없음 |

## 12단계 이삿짐 목록·예상 부피 계약 (확장)

### 적용 결정

- 이삿짐 목록은 프로젝트(=워크스페이스)에 속한다. 조회는 OWNER·EDITOR·VIEWER 모두, 가져오기·추가·수정·포함 여부 변경·삭제는 OWNER·EDITOR만 할 수 있다. 응답의 `editable`이 이 권한을 나타낸다. 견적 요청·업체 역할은 후속 단계에서 정한다.
- 자동 생성 출처는 `workspace_document.pages[].furniture[]` 중 `status = OWNED`인 가구다. 별도 보유 가구 원장이 없으므로 가구 `id`를 보유 실물 ID로 쓴다. 같은 ID가 여러 페이지(복제 페이지)에 있으면 첫 페이지의 배치만 한 번 가져오고, 같은 모델·이름이라도 ID가 다르면 각각 수량 1로 가져온다. 이름·모델명으로는 중복을 판단하지 않는다.
- 방은 가져올 때의 배치에서 가구 중심점이 들어 있는 방을 스냅샷(`roomId`, `roomName`)으로 저장한다. 방 안에 없으면 `roomId: null`이며 응답에서 `roomKey: "UNCLASSIFIED"`, `roomName: "미분류"`다.
- 가져오기는 프로젝트 행을 잠그고 `(project_id, source_furniture_id)` UNIQUE에 없는 원본만 추가한다. 반복·동시 실행해도 원본당 한 행이며, 기존 품목의 수정값·제외 상태·수동 품목은 바꾸지 않는다.
- **삭제 후 재생성 정책**: 품목 삭제는 소프트 삭제다. 자동 생성 품목을 삭제하면 tombstone이 남아 이후 가져오기에서 같은 원본 ID를 다시 만들지 않는다. 이사에서 잠시 빼려면 삭제 대신 제외(`included: false`)를 쓴다.
- 워크스페이스에서 가구를 지우거나 상태를 바꿔도 이미 가져온 품목은 자동으로 바뀌거나 지워지지 않는다.
- 치수 단위는 워크스페이스 가구와 같은 mm(`가로 × 깊이 × 높이`)다. 입력 치수는 선택이며 각각 0 초과 1,000,000 이하, 소수 셋째 자리까지다. 가져온 원본 치수는 소수 셋째 자리로 반올림해 저장한다. 수량은 1~9,999 정수다.
- 부피는 `가로 × 깊이 × 높이 × 수량`(mm³)을 1,000,000,000으로 나눈 m³다. 서버는 BigDecimal로 반올림 없이 계산해 JSON 숫자로 반환하고, 화면이 표시할 때 반올림한다.
- 품목의 세 치수가 모두 있어야 `volumeEstimated: true`이고 `volumeM3`를 가진다. 하나라도 없으면 목록에는 남고 `volumeM3: null`이다.
- 집계(`summary`)의 `totalVolumeM3`에는 이사 대상(`included: true`)이고 부피가 산정된 품목만 더한다. `unestimatedCount`는 이사 대상이지만 치수가 없는 품목 수다. 제외한 품목은 `excludedCount`에만 센다.
- `rooms[]`는 현재 워크스페이스 방(`available: true`, 품목이 없어도 포함), 지금은 없는 스냅샷 방(`available: false`), `미분류` 순서이며 `미분류`는 항상 있다. 각 방은 `summary`와 종류별 `kinds[]`를 가진다. `kinds[]`는 `FURNITURE`, `BOX`, `OTHER`를 항상 모두 담는다. 화면은 필터 조합에 맞는 서버 집계를 그대로 표시한다.
- 모든 변경 API는 같은 트랜잭션에서 계산한 최신 목록·집계를 반환한다. 품목 ID는 경로의 프로젝트에 속할 때만 찾으며, 다른 프로젝트 품목은 `404 MOVING_ITEM_404`다.

### API 목록

| 기능 | 메서드·경로 | 권한 | 성공 |
| --- | --- | --- | --- |
| 목록·집계 조회 | `GET /api/projects/{projectId}/moving-items` | 참여자 | `200`, 목록 응답 |
| 보유 가구 가져오기 | `POST /api/projects/{projectId}/moving-items/imports` | OWNER·EDITOR | `200`, `{ createdCount, inventory }` |
| 박스·기타 품목 추가 | `POST /api/projects/{projectId}/moving-items` | OWNER·EDITOR | `200`, 목록 응답 |
| 품목 수정 | `PUT /api/projects/{projectId}/moving-items/{itemId}` | OWNER·EDITOR | `200`, 목록 응답 |
| 이사 포함·제외 | `PATCH /api/projects/{projectId}/moving-items/{itemId}/inclusion` | OWNER·EDITOR | `200`, 목록 응답 |
| 품목 삭제 | `DELETE /api/projects/{projectId}/moving-items/{itemId}` | OWNER·EDITOR | `200`, 목록 응답 |

### 요청

```json
// POST /api/projects/7/moving-items — kind는 BOX 또는 OTHER, roomId·치수는 선택
{ "kind": "BOX", "name": "책 박스", "roomId": "room-bed", "quantity": 3,
  "widthMm": 400.5, "depthMm": 300, "heightMm": 250 }

// PUT /api/projects/7/moving-items/41 — 전체 값을 보낸다. 생략한 치수·roomId는 비운다
{ "kind": "FURNITURE", "name": "분해한 소파", "roomId": "room-living", "quantity": 1,
  "widthMm": 1800, "depthMm": 800, "heightMm": 900 }

// PATCH /api/projects/7/moving-items/41/inclusion
{ "included": false }
```

- 이름은 앞뒤 공백을 지운 뒤 1~100자다. 가져온 품목(`OWNED_FURNITURE`)의 `kind`는 `FURNITURE`, 수동 품목(`MANUAL`)은 `BOX`·`OTHER`만 허용한다.
- `roomId`는 현재 워크스페이스 방이어야 한다. 단, 수정 시 기존과 같은 `roomId`를 보내면 방이 워크스페이스에서 지워졌어도 스냅샷을 유지한다.

### 목록 응답

```json
{
  "projectId": 7,
  "editable": true,
  "units": { "dimension": "MM", "volume": "M3" },
  "summary": {
    "itemCount": 4, "includedCount": 3, "excludedCount": 1, "unestimatedCount": 1,
    "includedQuantity": 5, "totalVolumeM3": 1.3861125
  },
  "rooms": [{
    "roomKey": "room-living", "roomId": "room-living", "roomName": "거실",
    "unclassified": false, "available": true,
    "summary": { "itemCount": 2, "includedCount": 1, "excludedCount": 1, "unestimatedCount": 0,
                 "includedQuantity": 1, "totalVolumeM3": 1.296 },
    "kinds": [{ "kind": "FURNITURE", "summary": { "...": "..." } }, { "kind": "BOX", "summary": {} }, { "kind": "OTHER", "summary": {} }]
  }, {
    "roomKey": "UNCLASSIFIED", "roomId": null, "roomName": "미분류",
    "unclassified": true, "available": false, "summary": {}, "kinds": []
  }],
  "kinds": [{ "kind": "FURNITURE", "summary": {} }, { "kind": "BOX", "summary": {} }, { "kind": "OTHER", "summary": {} }],
  "items": [{
    "id": 41, "source": "OWNED_FURNITURE", "sourceFurnitureId": "sofa-a", "sourceFurnitureKind": "sofa",
    "kind": "FURNITURE", "name": "3인 소파",
    "roomKey": "room-living", "roomId": "room-living", "roomName": "거실",
    "quantity": 1, "widthMm": 1800.000, "depthMm": 800.000, "heightMm": 900.000,
    "included": true, "volumeEstimated": true, "volumeM3": 1.296,
    "createdAt": "2026-12-17T01:00:00", "updatedAt": "2026-12-17T01:00:00"
  }, {
    "id": 44, "source": "MANUAL", "sourceFurnitureId": null, "sourceFurnitureKind": null,
    "kind": "OTHER", "name": "화분",
    "roomKey": "UNCLASSIFIED", "roomId": null, "roomName": "미분류",
    "quantity": 2, "widthMm": 300.000, "depthMm": null, "heightMm": null,
    "included": true, "volumeEstimated": false, "volumeM3": null,
    "createdAt": "2026-12-17T01:05:00", "updatedAt": "2026-12-17T01:05:00"
  }]
}
```

예시의 `"...": "..."`와 빈 `{}`·`[]`는 같은 형식을 줄여 쓴 것이다. 시각은 UTC다. 목록은 품목 ID 오름차순이다.

### 이삿짐 오류

| HTTP | 코드 | 조건·복구 |
| --- | --- | --- |
| `400` | `COMMON_400` | 필수값 누락, 이름 길이, 수량·치수 범위·소수 자릿수, 출처에 맞지 않는 `kind` |
| `403` | `PROJECT_403` | 참여자가 아니거나 VIEWER가 변경을 요청함 |
| `404` | `PROJECT_404` | 프로젝트가 없거나 삭제됨 |
| `404` | `MOVING_ITEM_404` | 품목이 없거나 삭제됐거나 다른 프로젝트에 속함 |
| `404` | `MOVING_ROOM_404` | 요청한 `roomId`가 현재 워크스페이스에 없음 |

## 13단계 이사업체 회원·권한 계약 (확장)

### 적용 결정

- **서비스 역할**: `app_user.role`은 `USER`(기본)·`PARTNER`·`ADMIN`이다. 워크스페이스 역할(`OWNER`·`EDITOR`·`VIEWER`)과 별개이며 기존 회원은 V16 마이그레이션으로 `USER`가 되어 지금 권한을 유지한다. `PARTNER`는 가입 승인 트랜잭션에서만, `ADMIN`은 운영자가 DB에서만 지정한다. 어떤 요청 본문으로도 역할·승인 상태를 바꿀 수 없다(알 수 없는 필드는 무시).
- **역할 확인 시점**: JWT에는 회원 ID만 있다. 서버는 요청마다 DB의 현재 가입 완료 여부·역할을 읽어 경로 권한을 판단한다. 그래서 승인·역할 변경은 기존 Access Token에도 다음 요청부터 반영되고, 화면은 토큰 갱신(`POST /api/auth/refresh`) 또는 재로그인 뒤 `GET /api/users/me`의 `role`로 최신 역할을 받는다.
- **경로 권한**: `/api/admin/**`은 `ADMIN`, `/api/partner/**`는 `PARTNER`, 그 밖의 `/api/**`(신청 API 포함)는 가입 완료 회원이다. 역할이 부족하면 `403 AUTH_ADMIN_403`·`AUTH_PARTNER_403`이다.
- **소유 관계**: 신청·업체 API는 경로에 업체 ID를 받지 않고 로그인 회원(`manager_id`)으로 업체를 찾는다. 증빙 조회도 본인 업체 ID를 조건에 넣으므로 다른 업체 문서는 `404`다. 관리자 API만 업체 ID를 받는다.
- **회원당 신청 1건**: `moving_company.manager_id` UNIQUE. 신청 시작을 반복·동시에 보내도 하나만 만들고 기존 신청을 돌려준다. `ADMIN`·`PARTNER`는 새로 신청할 수 없다(`409 PARTNER_ROLE_409`).
- **상태 분리**(노션 24. 업체 가입 상태를 아래처럼 나눴다)

| 구분 | 값 | 바꾸는 사람 | 전이 |
| --- | --- | --- | --- |
| 가입 승인 `approvalStatus` | `DRAFT`·`PENDING`·`APPROVED`·`REJECTED` | 신청자(제출)·관리자(승인·반려) | `DRAFT→PENDING`, `PENDING→APPROVED/REJECTED`, `REJECTED→PENDING`(수정 후 재제출) |
| 영업 `businessStatus` | `OPEN`·`PAUSED` | 승인된 업체 | 자유 전환. 승인·이용 상태 불변 |
| 서비스 이용 `serviceStatus` | `ACTIVE`·`SUSPENDED`(원문 `SUSPENDED`) | 관리자 | 승인된 업체만. 정지 시 사유 필수. 승인 결과·역할 유지, 업체는 조회만 가능(`403 PARTNER_SUSPENDED`) |

- **심사 정합성**: 승인·반려는 업체 행을 `FOR UPDATE`로 잠근 뒤 `PENDING`일 때만 결정한다. 같은 결정을 반복하면 현재 결과를 `200`으로 돌려주고, 이미 다른 결과면 `409 PARTNER_REVIEW_409`다. 승인과 `USER→PARTNER` 변경은 한 트랜잭션이며, 회원이 `USER`가 아니면 승인도 되돌린다.
- **반려·재신청**: 반려 사유(1~500자)는 필수이며 신청자에게 그대로 보인다. 반려된 신청은 `editable`·`resubmittable`이 `true`이고 정보·증빙을 고쳐 다시 제출할 수 있다(횟수 제한 없음). 재제출 때 이전 사유는 다음 심사 결과로 바뀐다.
- **사업자등록번호**: 숫자 10자리와 국세청 검증번호 규칙을 확인하고 하이픈·공백은 무시해 숫자만 저장한다. 휴·폐업 조회는 관리자 심사에서 한다. **전체 업체에서 유일**하며 이미 쓰인 번호는 `409 PARTNER_BN_409`다(반려된 신청이 가진 번호도 포함, 분쟁은 운영자가 처리). 승인 후에는 바꿀 수 없다.
- **증빙 파일**: 본문이 파일 그대로인 업로드(멀티파트 아님). PDF·JPG·PNG를 파일 앞부분으로 판별하고 10MB, 업체당 5개까지다. 기존 비공개 저장소(`FileStorage`, `partner-documents/{업체 ID}/{UUID}.{확장자}`)에 저장하며 공개 URL이 없다. 파일을 먼저 저장하고 업체 행을 잠근 트랜잭션에서 연결하며, 실패하면 저장한 파일만 지워 기존 신청·증빙 연결을 보존한다. 조회는 신청자 본인(`/api/partner-applications/me/documents/{id}`)과 관리자(`/api/admin/...`)만 가능하고 `Content-Disposition: attachment`, `Cache-Control: no-store`, `X-Content-Type-Options: nosniff`로 내려준다. 저장 위치·사업자 정보는 응답(다른 업체)과 로그에 남기지 않는다.
- **제출 조건**: 사업자 정보(업체명·사업자등록번호·대표자·연락처·주소)와 사업자등록증(`BUSINESS_REGISTRATION`) 1개 이상. 응답 `missing`에 부족한 항목(`BUSINESS_INFO`, `BUSINESS_REGISTRATION`)을 준다.
- **서비스 지역·제공 서비스**: 저장소에 지역 모델이 없어 시·도 17개 코드를 쓴다. 이사 유형 5개·부가 서비스 8개 코드와 함께 `GET /api/partner-options`가 표시 이름을 준다. 저장은 보낸 목록으로 전체 교체(중복 제거, 빈 목록 허용)한다.
- 견적 요청·제출·매칭과 관리자 화면은 이후 단계다. 이번 단계의 관리자 기능은 API만 제공한다.
## 12단계 이삿짐 목록·예상 부피 계약 (확장)

### 적용 결정

- 이삿짐 목록은 프로젝트(=워크스페이스)에 속한다. 조회는 OWNER·EDITOR·VIEWER 모두, 가져오기·추가·수정·포함 여부 변경·삭제는 OWNER·EDITOR만 할 수 있다. 응답의 `editable`이 이 권한을 나타낸다. 견적 요청·업체 역할은 후속 단계에서 정한다.
- 자동 생성 출처는 `workspace_document.pages[].furniture[]` 중 `status = OWNED`인 가구다. 별도 보유 가구 원장이 없으므로 가구 `id`를 보유 실물 ID로 쓴다. 같은 ID가 여러 페이지(복제 페이지)에 있으면 첫 페이지의 배치만 한 번 가져오고, 같은 모델·이름이라도 ID가 다르면 각각 수량 1로 가져온다. 이름·모델명으로는 중복을 판단하지 않는다.
- 방은 가져올 때의 배치에서 가구 중심점이 들어 있는 방을 스냅샷(`roomId`, `roomName`)으로 저장한다. 방 안에 없으면 `roomId: null`이며 응답에서 `roomKey: "UNCLASSIFIED"`, `roomName: "미분류"`다.
- 가져오기는 프로젝트 행을 잠그고 `(project_id, source_furniture_id)` UNIQUE에 없는 원본만 추가한다. 반복·동시 실행해도 원본당 한 행이며, 기존 품목의 수정값·제외 상태·수동 품목은 바꾸지 않는다.
- **삭제 후 재생성 정책**: 품목 삭제는 소프트 삭제다. 자동 생성 품목을 삭제하면 tombstone이 남아 이후 가져오기에서 같은 원본 ID를 다시 만들지 않는다. 이사에서 잠시 빼려면 삭제 대신 제외(`included: false`)를 쓴다.
- 워크스페이스에서 가구를 지우거나 상태를 바꿔도 이미 가져온 품목은 자동으로 바뀌거나 지워지지 않는다.
- 치수 단위는 워크스페이스 가구와 같은 mm(`가로 × 깊이 × 높이`)다. 입력 치수는 선택이며 각각 0 초과 1,000,000 이하, 소수 셋째 자리까지다. 가져온 원본 치수는 소수 셋째 자리로 반올림해 저장한다. 수량은 1~9,999 정수다.
- 부피는 `가로 × 깊이 × 높이 × 수량`(mm³)을 1,000,000,000으로 나눈 m³다. 서버는 BigDecimal로 반올림 없이 계산해 JSON 숫자로 반환하고, 화면이 표시할 때 반올림한다.
- 품목의 세 치수가 모두 있어야 `volumeEstimated: true`이고 `volumeM3`를 가진다. 하나라도 없으면 목록에는 남고 `volumeM3: null`이다.
- 집계(`summary`)의 `totalVolumeM3`에는 이사 대상(`included: true`)이고 부피가 산정된 품목만 더한다. `unestimatedCount`는 이사 대상이지만 치수가 없는 품목 수다. 제외한 품목은 `excludedCount`에만 센다.
- `rooms[]`는 현재 워크스페이스 방(`available: true`, 품목이 없어도 포함), 지금은 없는 스냅샷 방(`available: false`), `미분류` 순서이며 `미분류`는 항상 있다. 각 방은 `summary`와 종류별 `kinds[]`를 가진다. `kinds[]`는 `FURNITURE`, `BOX`, `OTHER`를 항상 모두 담는다. 화면은 필터 조합에 맞는 서버 집계를 그대로 표시한다.
- 모든 변경 API는 같은 트랜잭션에서 계산한 최신 목록·집계를 반환한다. 품목 ID는 경로의 프로젝트에 속할 때만 찾으며, 다른 프로젝트 품목은 `404 MOVING_ITEM_404`다.

### API 목록

| 기능 | 메서드·경로 | 권한 | 성공 |
| --- | --- | --- | --- |
| 내 정보(역할 포함) | `GET /api/users/me` | 로그인 | `200`, `role` 추가 |
| 선택 항목 | `GET /api/partner-options` | 가입 완료 | `200`, 지역·이사 유형·부가 서비스 |
| 내 신청 조회 | `GET /api/partner-applications/me` | 가입 완료 | `200`, 없으면 `data: null` |
| 신청 시작 | `POST /api/partner-applications/me` | 가입 완료 `USER` | `200`, 있으면 기존 신청 |
| 사업자 정보 저장 | `PUT /api/partner-applications/me` | 신청자(`DRAFT`·`REJECTED`) | `200` |
| 증빙 업로드 | `POST /api/partner-applications/me/documents?type=&fileName=` | 신청자(`DRAFT`·`REJECTED`) | `200`, 신청 전체 |
| 증빙 받기 | `GET /api/partner-applications/me/documents/{documentId}` | 신청자 본인 | `200`, 파일 |
| 증빙 삭제 | `DELETE /api/partner-applications/me/documents/{documentId}` | 신청자(`DRAFT`·`REJECTED`) | `200` |
| 제출 | `POST /api/partner-applications/me/submit` | 신청자 | `200`, `PENDING`(이미 심사 중이면 그대로) |
| 심사 목록 | `GET /api/admin/partner-applications?status=&page=&size=` | `ADMIN` | `200`, `status` 생략 시 `DRAFT` 제외 전체 |
| 심사 상세 | `GET /api/admin/partner-applications/{companyId}` | `ADMIN` | `200` |
| 심사용 증빙 받기 | `GET /api/admin/partner-applications/{companyId}/documents/{documentId}` | `ADMIN` | `200`, 파일 |
| 승인 | `POST /api/admin/partner-applications/{companyId}/approve` | `ADMIN` | `200`, 회원 역할 `PARTNER` |
| 반려 | `POST /api/admin/partner-applications/{companyId}/reject` | `ADMIN` | `200` |
| 서비스 이용 상태 | `PATCH /api/admin/partners/{companyId}/service-status` | `ADMIN` | `200` |
| 내 업체 프로필 | `GET /api/partner/me` | `PARTNER` | `200` |
| 프로필 수정 | `PUT /api/partner/me/profile` | `PARTNER`, 이용 중 | `200` |
| 서비스 지역 | `PUT /api/partner/me/regions` | `PARTNER`, 이용 중 | `200` |
| 제공 서비스 | `PUT /api/partner/me/services` | `PARTNER`, 이용 중 | `200` |
| 영업 상태 | `PATCH /api/partner/me/business-status` | `PARTNER`, 이용 중 | `200` |
| 목록·집계 조회 | `GET /api/projects/{projectId}/moving-items` | 참여자 | `200`, 목록 응답 |
| 보유 가구 가져오기 | `POST /api/projects/{projectId}/moving-items/imports` | OWNER·EDITOR | `200`, `{ createdCount, inventory }` |
| 박스·기타 품목 추가 | `POST /api/projects/{projectId}/moving-items` | OWNER·EDITOR | `200`, 목록 응답 |
| 품목 수정 | `PUT /api/projects/{projectId}/moving-items/{itemId}` | OWNER·EDITOR | `200`, 목록 응답 |
| 이사 포함·제외 | `PATCH /api/projects/{projectId}/moving-items/{itemId}/inclusion` | OWNER·EDITOR | `200`, 목록 응답 |
| 품목 삭제 | `DELETE /api/projects/{projectId}/moving-items/{itemId}` | OWNER·EDITOR | `200`, 목록 응답 |

### 요청

```json
// POST /api/partner-applications/me
{ "companyName": "튼튼이사" }

// PUT /api/partner-applications/me  (introduction 선택)
{ "name": "튼튼이사", "businessNumber": "124-81-00998", "representativeName": "김대표",
  "phone": "010-1234-5678", "businessAddress": "서울시 강남구 테헤란로 1", "introduction": "꼼꼼한 포장이사" }

// POST /api/partner-applications/me/documents?type=BUSINESS_REGISTRATION&fileName=사업자등록증.pdf
// Content-Type: application/octet-stream, 본문 = 파일 바이트

// POST /api/admin/partner-applications/12/reject
{ "reason": "사업자등록증이 흐립니다. 다시 올려 주세요." }

// PATCH /api/admin/partners/12/service-status  (SUSPENDED면 reason 필수)
{ "status": "SUSPENDED", "reason": "민원 확인 중" }

// PUT /api/partner/me/profile  (사업자등록번호·상태 필드 없음)
{ "name": "튼튼이사 강남점", "representativeName": "김대표", "phone": "02-555-1234",
  "businessAddress": "서울시 강남구 2", "introduction": "새 소개" }

// PUT /api/partner/me/regions
{ "regions": ["SEOUL", "GYEONGGI"] }

// PUT /api/partner/me/services
{ "moveTypes": ["HOME", "OFFICE"], "serviceOptions": ["FULL_PACKING", "CLEANING"] }

// PATCH /api/partner/me/business-status
{ "status": "PAUSED" }
```

### 응답

```json
// 신청(본인·관리자 공통). 저장 위치(objectKey)는 없다.
{
  "id": 12, "managerId": 7, "name": "튼튼이사", "businessNumber": "1248100998",
  "representativeName": "김대표", "phone": "010-1234-5678", "businessAddress": "서울시 강남구 테헤란로 1",
  "introduction": "꼼꼼한 포장이사", "approvalStatus": "REJECTED", "serviceStatus": "ACTIVE",
  "rejectionReason": "사업자등록증이 흐립니다.", "editable": true, "resubmittable": true, "missing": [],
  "documents": [{ "id": 31, "type": "BUSINESS_REGISTRATION", "originalName": "사업자등록증.pdf",
                  "mimeType": "application/pdf", "sizeBytes": 183022, "createdAt": "2026-12-17T01:00:00" }],
  "submittedAt": "2026-12-17T01:02:00", "reviewedAt": "2026-12-17T02:00:00",
  "createdAt": "2026-12-17T00:58:00", "updatedAt": "2026-12-17T02:00:00"
}

// 업체 프로필 (GET /api/partner/me 및 업체 변경 API)
{
  "id": 12, "name": "튼튼이사", "businessNumber": "1248100998", "representativeName": "김대표",
  "phone": "010-1234-5678", "businessAddress": "서울시 강남구 테헤란로 1", "introduction": "꼼꼼한 포장이사",
  "approvalStatus": "APPROVED", "businessStatus": "OPEN", "serviceStatus": "ACTIVE", "serviceStatusReason": null,
  "editable": true, "regions": ["GYEONGGI", "SEOUL"], "moveTypes": ["HOME"], "serviceOptions": ["FULL_PACKING"],
  "updatedAt": "2026-12-17T03:00:00"
}

// 선택 항목 (GET /api/partner-options)
{ "regions": [{ "code": "SEOUL", "label": "서울특별시" }],
  "moveTypes": [{ "code": "HOME", "label": "가정 이사" }],
  "serviceOptions": [{ "code": "FULL_PACKING", "label": "포장 이사" }] }
```

심사 목록은 `{ content: [{ id, managerId, name, businessNumber, representativeName, approvalStatus, submittedAt, reviewedAt }], page, size, totalElements, totalPages }`이며 제출 시각이 이른 순이다. 시각은 UTC다.

### 이사업체 오류

| HTTP | 코드 | 조건·복구 |
| --- | --- | --- |
| `400` | `COMMON_400` | 필수값·길이, 사업자등록번호 형식·검증번호, 연락처 형식, 알 수 없는 지역·서비스 코드, 반려·정지 사유 누락 |
| `400` | `PARTNER_SUBMIT_400` | 사업자 정보 또는 사업자등록증 없이 제출 |
| `400` | `PARTNER_DOC_400` | PDF·JPG·PNG가 아니거나 빈 파일 |
| `403` | `AUTH_PARTNER_403` / `AUTH_ADMIN_403` | 역할 부족. 화면은 신청·상태 화면으로 안내 |
| `403` | `PARTNER_SUSPENDED` | 서비스 이용 정지 업체의 변경 요청 |
| `404` | `PARTNER_404` | 신청이 없음(관리자에게는 작성 중 신청도 없음으로 보임) |
| `404` | `PARTNER_DOC_404` | 증빙이 없거나 다른 업체의 것 |
| `404` | `PARTNER_COMPANY_404` | 승인된 업체가 없음 |
| `409` | `PARTNER_ROLE_409` | `ADMIN`·`PARTNER`의 신규 신청 |
| `409` | `PARTNER_409` | 심사 중·승인된 신청 수정·증빙 변경 |
| `409` | `PARTNER_BN_409` | 이미 등록된 사업자등록번호 |
| `409` | `PARTNER_DOC_409` | 증빙 5개 초과 |
| `409` | `PARTNER_REVIEW_409` | 이미 다른 결과로 심사됨, 작성 중 신청 심사, 승인 대상이 일반 회원이 아님 |
| `413` | `PARTNER_DOC_413` | 증빙 10MB 초과 |
// POST /api/projects/7/moving-items — kind는 BOX 또는 OTHER, roomId·치수는 선택
{ "kind": "BOX", "name": "책 박스", "roomId": "room-bed", "quantity": 3,
  "widthMm": 400.5, "depthMm": 300, "heightMm": 250 }

// PUT /api/projects/7/moving-items/41 — 전체 값을 보낸다. 생략한 치수·roomId는 비운다
{ "kind": "FURNITURE", "name": "분해한 소파", "roomId": "room-living", "quantity": 1,
  "widthMm": 1800, "depthMm": 800, "heightMm": 900 }

// PATCH /api/projects/7/moving-items/41/inclusion
{ "included": false }
```

- 이름은 앞뒤 공백을 지운 뒤 1~100자다. 가져온 품목(`OWNED_FURNITURE`)의 `kind`는 `FURNITURE`, 수동 품목(`MANUAL`)은 `BOX`·`OTHER`만 허용한다.
- `roomId`는 현재 워크스페이스 방이어야 한다. 단, 수정 시 기존과 같은 `roomId`를 보내면 방이 워크스페이스에서 지워졌어도 스냅샷을 유지한다.

### 목록 응답

```json
{
  "projectId": 7,
  "editable": true,
  "units": { "dimension": "MM", "volume": "M3" },
  "summary": {
    "itemCount": 4, "includedCount": 3, "excludedCount": 1, "unestimatedCount": 1,
    "includedQuantity": 5, "totalVolumeM3": 1.3861125
  },
  "rooms": [{
    "roomKey": "room-living", "roomId": "room-living", "roomName": "거실",
    "unclassified": false, "available": true,
    "summary": { "itemCount": 2, "includedCount": 1, "excludedCount": 1, "unestimatedCount": 0,
                 "includedQuantity": 1, "totalVolumeM3": 1.296 },
    "kinds": [{ "kind": "FURNITURE", "summary": { "...": "..." } }, { "kind": "BOX", "summary": {} }, { "kind": "OTHER", "summary": {} }]
  }, {
    "roomKey": "UNCLASSIFIED", "roomId": null, "roomName": "미분류",
    "unclassified": true, "available": false, "summary": {}, "kinds": []
  }],
  "kinds": [{ "kind": "FURNITURE", "summary": {} }, { "kind": "BOX", "summary": {} }, { "kind": "OTHER", "summary": {} }],
  "items": [{
    "id": 41, "source": "OWNED_FURNITURE", "sourceFurnitureId": "sofa-a", "sourceFurnitureKind": "sofa",
    "kind": "FURNITURE", "name": "3인 소파",
    "roomKey": "room-living", "roomId": "room-living", "roomName": "거실",
    "quantity": 1, "widthMm": 1800.000, "depthMm": 800.000, "heightMm": 900.000,
    "included": true, "volumeEstimated": true, "volumeM3": 1.296,
    "createdAt": "2026-12-17T01:00:00", "updatedAt": "2026-12-17T01:00:00"
  }, {
    "id": 44, "source": "MANUAL", "sourceFurnitureId": null, "sourceFurnitureKind": null,
    "kind": "OTHER", "name": "화분",
    "roomKey": "UNCLASSIFIED", "roomId": null, "roomName": "미분류",
    "quantity": 2, "widthMm": 300.000, "depthMm": null, "heightMm": null,
    "included": true, "volumeEstimated": false, "volumeM3": null,
    "createdAt": "2026-12-17T01:05:00", "updatedAt": "2026-12-17T01:05:00"
  }]
}
```

예시의 `"...": "..."`와 빈 `{}`·`[]`는 같은 형식을 줄여 쓴 것이다. 시각은 UTC다. 목록은 품목 ID 오름차순이다.

### 이삿짐 오류

| HTTP | 코드 | 조건·복구 |
| --- | --- | --- |
| `400` | `COMMON_400` | 필수값 누락, 이름 길이, 수량·치수 범위·소수 자릿수, 출처에 맞지 않는 `kind` |
| `403` | `PROJECT_403` | 참여자가 아니거나 VIEWER가 변경을 요청함 |
| `404` | `PROJECT_404` | 프로젝트가 없거나 삭제됨 |
| `404` | `MOVING_ITEM_404` | 품목이 없거나 삭제됐거나 다른 프로젝트에 속함 |
| `404` | `MOVING_ROOM_404` | 요청한 `roomId`가 현재 워크스페이스에 없음 |

## 14단계 관리자 페이지·업체 승인 계약 (확장)

13단계 계약(가입 신청·승인·반려·`PARTNER` 부여·증빙 저장)을 그대로 쓰고 아래를 더하거나 바꿨다.

### 적용 결정

- **관리자 권한**: 서비스 역할 `ADMIN`만 쓴다. 워크스페이스 역할(`OWNER`·`EDITOR`·`VIEWER`)과 독립이다. `/api/admin/**` 경로에서 한 번, 각 관리자 유스케이스(목록·상세·승인·반려·이용 상태·감사 로그·대시보드)에서 한 번 더 DB의 현재 역할을 확인한다. 화면의 관리자 라우터 가드는 진입만 제어한다.
- **검토 이력**: `partner_review_event`에 제출(`SUBMITTED`)·승인(`APPROVED`)·반려(`REJECTED`)를 시간순으로 모두 남긴다. `moving_company.rejection_reason`은 마지막 결과만 담는다. 신청자 응답 `reviewHistory`에는 종류·사유·시각만, 관리자 상세 `history`에는 처리자 ID까지 담는다.
- **재신청**: 반려(`REJECTED`)된 신청은 같은 신청 행을 고쳐 다시 제출한다(`REJECTED→PENDING`). 회원당 신청은 하나이고 이전 반려 사유는 이력에 남는다.
- **이용 정지**: `/api/partner/**`는 `PARTNER` 역할에 더해 업체가 승인·이용 중(`ACTIVE`)이어야 한다. 요청마다 DB의 현재 업체 상태를 보므로 **정지 전에 발급된 JWT로도 업체 기능을 쓸 수 없다**(`403 PARTNER_SUSPENDED`). 정지 사유를 볼 수 있게 `GET /api/partner/me`만 열어 둔다. 해제(`ACTIVE`)하면 다음 요청부터 승인 상태대로 복구된다. 정지는 승인 결과·역할·영업 상태를 바꾸지 않는다.
- **같은 요청 반복**: 같은 승인·반려·이용 상태 요청은 현재 결과를 `200`으로 돌려주고 이력·감사 로그를 더 남기지 않는다(정지 사유도 처음 값 유지).
- **감사 로그**: `admin_audit_log`에 처리 관리자, 작업(`PARTNER_APPROVE`·`PARTNER_REJECT`·`PARTNER_SUSPEND`·`PARTNER_RESUME`, 21단계부터 `REPORT_RESOLVE`·`REPORT_DISMISS`·`REVIEW_HIDE`), 대상(`PARTNER_COMPANY`·`REPORT`·`REVIEW`, 대상 ID, 대상 회원 ID), 변경 전후 상태·역할, 사유, 처리 시각(UTC)을 남긴다. 상태를 바꾸는 같은 트랜잭션에서 기록해 변경이 되돌려지면 로그도 남지 않는다. 증빙 파일 내용·저장 위치·인증 토큰은 남기지 않는다.

### API 목록 (추가·변경)

| 기능 | 메서드·경로 | 권한 | 성공 |
| --- | --- | --- | --- |
| 대시보드 | `GET /api/admin/dashboard` | `ADMIN` | `200`, `{ pendingApplications, rejectedApplications, activePartners, suspendedPartners }` |
| 신청 목록 | `GET /api/admin/partner-applications?status=&q=&page=&size=` | `ADMIN` | `200`, `q`는 업체명·사업자등록번호 부분 일치(하이픈 무시) |
| 신청 상세 | `GET /api/admin/partner-applications/{companyId}` | `ADMIN` | `200`, `{ application, applicant, history }` (13단계 응답에서 변경) |
| 등록 업체 목록 | `GET /api/admin/partners?serviceStatus=&q=&page=&size=` | `ADMIN` | `200`, 승인 업체, 최근 승인 순 |
| 이용 정지·해제 | `PATCH /api/admin/partners/{companyId}/service-status` | `ADMIN` | `200`, 같은 상태면 변경 없음 |
| 감사 로그 | `GET /api/admin/audit-logs?targetType=&targetId=&page=&size=` | `ADMIN` | `200`, 최근 순 |
| 내 신청 | `GET /api/partner-applications/me` | 가입 완료 | `reviewHistory` 추가 |

### 응답

```json
// GET /api/admin/partner-applications/12
{
  "application": { "id": 12, "name": "튼튼이사", "approvalStatus": "PENDING", "reviewHistory": [], "...": "13단계 신청 응답" },
  "applicant": { "id": 7, "displayName": "민지", "email": "a@example.com", "role": "USER" },
  "history": [
    { "id": 1, "companyId": 12, "eventType": "SUBMITTED", "actorId": 7, "reason": null, "createdAt": "2026-12-17T01:00:00" },
    { "id": 2, "companyId": 12, "eventType": "REJECTED", "actorId": 3, "reason": "사업자등록증이 흐립니다.", "createdAt": "2026-12-17T02:00:00" }
  ]
}

// GET /api/admin/partners  의 content[]
{ "id": 12, "managerId": 7, "name": "튼튼이사", "businessNumber": "1248100998", "businessStatus": "OPEN",
  "serviceStatus": "SUSPENDED", "serviceStatusReason": "민원 확인 중", "approvedAt": "2026-12-17T03:00:00",
  "updatedAt": "2026-12-17T04:00:00" }

// GET /api/admin/audit-logs  의 content[]
{ "id": 9, "adminId": 3, "action": "PARTNER_APPROVE", "targetType": "PARTNER_COMPANY", "targetId": 12,
  "targetUserId": 7, "beforeState": "PENDING", "afterState": "APPROVED", "beforeRole": "USER", "afterRole": "PARTNER",
  "reason": null, "createdAt": "2026-12-17T03:00:00" }

// GET /api/partner-applications/me 의 reviewHistory[] (처리자 없음)
{ "type": "REJECTED", "reason": "사업자등록증이 흐립니다.", "createdAt": "2026-12-17T02:00:00" }
```

목록은 모두 `{ content, page, size, totalElements, totalPages }`이다.

### 관리자 오류

| HTTP | 코드 | 조건 |
| --- | --- | --- |
| `403` | `AUTH_ADMIN_403` | `ADMIN`이 아닌 회원의 관리자 API(경로·서비스 모두) |
| `403` | `PARTNER_SUSPENDED` | 이용 정지 업체의 업체 기능 요청(정지 전 발급 토큰 포함) |
| `404` | `PARTNER_404` / `PARTNER_COMPANY_404` | 신청·승인 업체 없음 |
| `409` | `PARTNER_REVIEW_409` | 반대 결정, 작성 중 신청 심사 |

## 15단계 사용자 이사 견적 요청 계약 (확장)

### 적용 결정

- **권한(프로젝트 권한 재사용)**: 조회는 프로젝트 참여자 모두, 작성 시작·임시 저장은 `OWNER`·`EDITOR`, 게시·취소·재요청은 `OWNER`만 한다(업체에 이사 조건을 보내는 결정이라 프로젝트 관리 권한과 같게 둠). 요청은 항상 경로의 프로젝트에서 찾으므로 다른 프로젝트 요청은 `404 QUOTE_404`, 비참여자는 `403 PROJECT_403`이다.
- **상태**: `DRAFT`(작성 중) → `OPEN`(모집 중) → `CLOSED`(마감). `DRAFT`·`OPEN`·`CLOSED`에서 `CANCELLED`로 취소할 수 있다. 원문 `OPEN / CLOSED / CANCELLED`에 노션의 작성 단계 `DRAFT`를 더했고, 18단계에서 매칭이 확정된 `MATCHED`를 더했다(업체의 답을 기다리는 동안에는 상태를 바꾸지 않는다).
- **진행 중 요청 1개**: 프로젝트마다 `DRAFT`·`OPEN` 요청은 하나다. 프로젝트 행을 잠근 뒤 확인하며, 작성 시작 시 작성 중 요청이 있으면 그것을 돌려주고(이어서 작성), 모집 중이면 `409 QUOTE_ACTIVE_409`다.
- **중복 방지**: 작성 시작·재요청은 `createKey`(UUID)를 받아 `UK(project_id, create_key)`로 같은 요청을 다시 만들지 않는다(ERD 원문 정책). 게시는 요청 행을 잠그고 이미 `OPEN`이면 그대로 돌려준다.
- **임시 저장**: `PUT`은 보낸 항목(출발지·도착지·작업 환경·일정·서비스·첨부·요청 사항)만 바꾸고, 항목 안은 보낸 값으로 덮어쓴다. 작성 중에는 비워 둘 수 있고, 값이 있으면 형식을 확인한다. 응답 `missing`이 게시에 아직 필요한 항목이다.
- **주소·지역**: 우편번호(숫자 5자리)·도로명 기본 주소·상세 주소와 지역 코드(13단계 시·도 17개)를 받는다. 주소 검색은 화면이 카카오(다음) 우편번호 서비스로 하며 서버는 형식만 확인한다(별도 키 불필요). 업체 필터에는 지역 코드만 쓴다.
- **일정**: 이사 예정일(KST 날짜)은 오늘 ~ 1년 안, 희망 시간대는 `MORNING`·`AFTERNOON`·`FLEXIBLE`.
- **작업 환경**: 출발지·도착지마다 층수(-5~99, 0 제외, 지하는 음수), 엘리베이터 여부, 주차(`AVAILABLE`·`LIMITED`·`UNAVAILABLE`).
- **이사 유형·부가 서비스**: 13단계 업체 설정과 같은 코드(`GET /api/partner-options`의 `moveTypes`·`serviceOptions`)를 분류별로 검증한다.
- **게시 시점 고정**: 게시는 한 트랜잭션에서 ① 필수 항목 ② 첨부 상태(이삿짐 첨부 시 이사 대상 품목 1개 이상) ③ 일정(마감까지 12시간 이상)을 확인하고, 이삿짐 고정본(이사 대상 품목·치수·수량·미산정 여부·서버 집계 JSON)과 배치도 고정(지금 배치를 이름 붙인 저장 버전 `견적 요청 #{id} 첨부`로 저장, 자동 정리 대상 아님)을 만든 뒤 상태를 `OPEN`으로 바꾼다. 하나라도 실패하면 모두 되돌린다. 이후 원본 이삿짐·배치를 바꿔도 게시된 첨부는 바뀌지 않는다.
- **마감**: `closesAt = min(게시 + 72시간, 이사 전날 18:00 KST)`(UTC로 저장). 마감까지 12시간이 안 되면 게시를 거부한다(`QUOTE_SCHEDULE_400`). 마감 시각이 지난 `OPEN`은 조회할 때마다(해당 프로젝트)와 1분마다(전체) `CLOSED`로 바뀐다. 마감 뒤에는 고칠 수 없고 취소·재요청만 할 수 있다.
- **재요청**: `CLOSED`·`CANCELLED` 요청에서만 한다. 조건(주소·작업 환경·희망 시간·유형·서비스·첨부 여부·요청 사항)을 복사한 새 `DRAFT`를 만들고 `previousRequestId`로 이전 요청을 잇는다. 이전 요청과 고정본은 그대로 남는다. 지난 이사일은 복사하지 않고, 이삿짐·배치도는 새로 게시할 때 다시 고정한다.
- **대상 업체**: 승인(`APPROVED`)·이용 중(`ACTIVE`)·영업 중(`OPEN`)이고 **출발지 지역 코드**를 서비스 지역에 둔 업체다(작업을 시작하는 곳 기준. 기존 명세에 기준이 없어 정했다). 이사 유형을 하나라도 설정한 업체는 요청 유형을 제공해야 하고, 유형을 설정하지 않은 업체는 지역만 본다. 업체 상태는 조회 시점 값으로 계산하므로 정지·휴업 업체는 바로 빠진다.
- **열람 범위**: 이 단계 API는 프로젝트 참여자만 쓴다. 업체에는 이후 단계에서 지역 코드·이삿짐 고정본·고정 배치만 공개하고, 상세 주소·연락처·비공개 배치는 매칭 확정 전에는 공개하지 않는다. 기존 공개 배치도 링크(`/api/public/layout-shares`)와 견적 첨부 열람은 서로 다른 권한으로 검증한다.

### API 목록

| 기능 | 메서드·경로 | 권한 | 성공 |
| --- | --- | --- | --- |
| 목록 | `GET /api/projects/{projectId}/quote-requests` | 참여자 | `200`, 최근 순 요약 |
| 작성 시작 | `POST /api/projects/{projectId}/quote-requests` | OWNER·EDITOR | `200`, `{ createKey }` |
| 이어서 작성 | `GET /api/projects/{projectId}/quote-requests/draft` | 참여자 | `200`, 없으면 `data: null` |
| 상세 | `GET /api/projects/{projectId}/quote-requests/{requestId}` | 참여자 | `200` |
| 임시 저장 | `PUT /api/projects/{projectId}/quote-requests/{requestId}` | OWNER·EDITOR, `DRAFT` | `200` |
| 이삿짐 첨부 | `GET .../{requestId}/inventory` | 참여자 | `200`, 작성 중이면 현재(`live: true`), 게시 뒤 고정본, 미첨부면 `null` |
| 배치도 첨부 | `GET .../{requestId}/layout` | 참여자 | `200`, 작성 중이면 현재 배치(`pinned: false`), 게시 뒤 고정 버전 |
| 대상 업체 | `GET .../{requestId}/targets` | 참여자 | `200` |
| 게시 | `POST .../{requestId}/publish` | OWNER | `200`, 이미 `OPEN`이면 그대로 |
| 취소 | `POST .../{requestId}/cancel` | OWNER | `200`, `{ reason? }` |
| 재요청 | `POST .../{requestId}/re-request` | OWNER, `CLOSED`·`CANCELLED` | `200`, `{ createKey }`, 새 `DRAFT` |

### 요청

```json
// PUT /api/projects/7/quote-requests/21  (보낸 항목만 바꿈)
{
  "origin": { "postalCode": "06236", "address": "서울 강남구 테헤란로 152", "addressDetail": "1201호", "regionCode": "SEOUL" },
  "destination": { "postalCode": "13529", "address": "경기 성남시 분당구 판교역로 166", "addressDetail": null, "regionCode": "GYEONGGI" },
  "originCondition": { "floor": 12, "elevator": true, "parking": "AVAILABLE" },
  "destinationCondition": { "floor": 3, "elevator": false, "parking": "LIMITED" },
  "schedule": { "moveDate": "2027-03-01", "preferredTime": "MORNING" },
  "services": { "moveType": "HOME", "serviceOptions": ["FULL_PACKING", "CLEANING"] },
  "attachments": { "includeInventory": true, "attachLayout": true },
  "memo": "피아노 있음"
}
```

### 응답

```json
// 상세 (GET/PUT/publish/cancel/re-request)
{
  "id": 21, "projectId": 7, "createdBy": 3, "status": "OPEN", "previousRequestId": null,
  "origin": { "postalCode": "06236", "address": "서울 강남구 테헤란로 152", "addressDetail": "1201호", "regionCode": "SEOUL" },
  "destination": { "...": "..." },
  "originCondition": { "floor": 12, "elevator": true, "parking": "AVAILABLE" },
  "destinationCondition": { "floor": 3, "elevator": false, "parking": "LIMITED" },
  "schedule": { "moveDate": "2027-03-01", "preferredTime": "MORNING" },
  "services": { "moveType": "HOME", "serviceOptions": ["CLEANING", "FULL_PACKING"] },
  "memo": "피아노 있음", "includeInventory": true, "attachLayout": true, "layoutVersionId": 55,
  "missing": [],
  "publishedAt": "2026-12-18T01:00:00", "closesAt": "2026-12-21T01:00:00",
  "cancelledAt": null, "cancelReason": null,
  "createdAt": "2026-12-18T00:40:00", "updatedAt": "2026-12-18T01:00:00"
}

// GET .../inventory  (게시 뒤 고정본: 이사 대상 품목만, 12단계 형식)
{ "live": false, "capturedAt": "2026-12-18T01:00:00", "units": { "dimension": "MM", "volume": "M3" },
  "summary": { "itemCount": 2, "includedCount": 1, "excludedCount": 1, "unestimatedCount": 0, "includedQuantity": 1, "totalVolumeM3": 1.296 },
  "rooms": [ { "roomKey": "room-living", "...": "..." } ], "items": [ { "name": "3인 소파", "volumeM3": 1.296, "...": "..." } ] }

// GET .../layout
{ "pinned": true, "versionId": 55, "versionNo": 4, "versionName": "견적 요청 #21 첨부", "pinnedAt": "2026-12-18T01:00:00",
  "pageCount": 1, "pages": [ { "id": "page-1", "rooms": [], "furniture": [] } ] }

// GET .../targets
{ "basis": "ORIGIN_REGION", "regionCode": "SEOUL", "moveType": "HOME", "count": 2,
  "companies": [ { "id": 12, "name": "튼튼이사" }, { "id": 15, "name": "바른이사" } ] }
```

`missing` 값: `ORIGIN_ADDRESS`, `ORIGIN_REGION`, `DESTINATION_ADDRESS`, `DESTINATION_REGION`, `ORIGIN_CONDITION`, `DESTINATION_CONDITION`, `MOVE_DATE`, `PREFERRED_TIME`, `MOVE_TYPE`. 시각은 UTC다.

### 견적 요청 오류

| HTTP | 코드 | 조건 |
| --- | --- | --- |
| `400` | `COMMON_400` | 우편번호·지역·층수·주차·시간대·서비스 코드·길이·createKey 형식 |
| `400` | `QUOTE_INCOMPLETE` | 필수 항목 누락, 이삿짐 첨부인데 이사 대상 품목 없음 |
| `400` | `QUOTE_SCHEDULE_400` | 지난 날짜·1년 초과, 마감까지 12시간 미만 |
| `403` | `PROJECT_403` | 비참여자, VIEWER의 작성, OWNER가 아닌 게시·취소·재요청 |
| `404` | `QUOTE_404` | 요청이 없거나 다른 프로젝트 요청 |
| `409` | `QUOTE_409` | 게시·종료된 요청 임시 저장 |
| `409` | `QUOTE_ACTIVE_409` | 진행 중 요청이 있는데 새로 시작·재요청 |
| `409` | `QUOTE_STATE_409` | 마감·취소된 요청 게시, 모집 중 요청 재요청 |
| `409` | `VERSION_409` | 배치도 고정 실패(이름 붙인 버전 한도). 게시 전체가 되돌려짐 |

## 16단계 이사업체 견적 플랫폼 계약 (확장)

### 요청 조회 적용 결정

- **권한**: `/api/partner/**`는 승인·이용 중인 `PARTNER`만 쓴다(13·14단계). 업체는 로그인한 회원의 `moving_company.manager_id`로만 찾으며 업체 ID를 요청에서 받지 않는다. 경로 권한과 별개로 서비스에서도 승인·이용 상태를 다시 확인한다.
- **대상 업체**: 15단계 대상 업체 규칙(승인·이용·영업 중, 출발지 지역, 이사 유형)을 목록·상세·첨부마다 지금 상태로 다시 판단한다. 견적을 낸 업체는 철회하지 않는 한 대상 조건이 바뀌거나 모집이 끝난 뒤에도 그 요청의 상세·첨부를 볼 수 있고, 요청이 취소되거나 다른 업체와 매칭이 확정되면(18단계) 닫힌다. 그 밖에 대상이 아니거나 게시된 적 없는 요청, 삭제된 프로젝트의 요청은 존재를 알리지 않고 `404 QUOTE_404`다.
- **신규 요청**: 모집 중(`OPEN`)이고 `closesAt`이 지나지 않은 요청이다. 상태 정리 작업 전이라도 시각으로 판단한다. 최근 게시 순, 같은 시각이면 ID가 큰 순이다.
- **공개 범위**: 지역 코드(시·도), 작업 환경(층·엘리베이터·주차), 일정, 이사 유형·부가 서비스, 요청 사항(`memo`), 고정 이삿짐·배치도만 준다. 주소·상세 주소·우편번호·연락처와 프로젝트·작성자·저장 버전 ID는 매칭 전이라 담지 않는다. `memo`는 요청자가 업체에 전하는 글이라 그대로 공개한다.
- **첨부**: 게시할 때 고정한 값만 읽는다. 이삿짐은 품목·가구·방 ID와 제외 품목 수를 빼고, 배치도는 공개 배치도 링크와 같은 항목만 담는다(평면도 원본 이미지 제외). 첨부하지 않았으면 응답에 `data`가 없다(공통 응답이 null을 생략).

### 요청 조회 API

| 기능 | 메서드·경로 | 성공 |
| --- | --- | --- |
| 신규 요청 목록 | `GET /api/partner/quote-requests?fromRegion=&toRegion=&moveDateFrom=&moveDateTo=&moveType=&page=&size=` | `200`, `{ content, page, size, totalElements, totalPages }` |
| 요청 상세 | `GET /api/partner/quote-requests/{requestId}` | `200` |
| 고정 이삿짐 | `GET /api/partner/quote-requests/{requestId}/inventory` | `200`, 미첨부면 `data` 없음 |
| 고정 배치도 | `GET /api/partner/quote-requests/{requestId}/layout` | `200`, 미첨부면 `data` 없음 |

지역·이사 유형은 `GET /api/partner-options` 코드, 이사일은 양 끝을 포함하는 KST 날짜(`yyyy-MM-dd`)다. 알 수 없는 코드나 시작이 끝보다 늦은 날짜는 `400 COMMON_400`이다.

```json
// 목록 content[]
{ "id": 21, "fromRegion": "SEOUL", "toRegion": "GYEONGGI", "moveDate": "2027-03-01", "preferredTime": "MORNING",
  "moveType": "HOME", "includeInventory": true, "attachLayout": true,
  "publishedAt": "2026-12-18T01:00:00", "closesAt": "2026-12-21T01:00:00" }

// 상세
{ "id": 21, "status": "OPEN", "fromRegion": "SEOUL", "toRegion": "GYEONGGI",
  "originCondition": { "floor": 12, "elevator": true, "parking": "AVAILABLE" },
  "destinationCondition": { "floor": 3, "elevator": false, "parking": "LIMITED" },
  "schedule": { "moveDate": "2027-03-01", "preferredTime": "MORNING" },
  "services": { "moveType": "HOME", "serviceOptions": ["FULL_PACKING"] }, "memo": "피아노 있음",
  "includeInventory": true, "attachLayout": true,
  "publishedAt": "2026-12-18T01:00:00", "closesAt": "2026-12-21T01:00:00" }

// 이삿짐
{ "capturedAt": "2026-12-18T01:00:00", "units": { "dimension": "MM", "volume": "M3" },
  "summary": { "itemCount": 1, "totalQuantity": 1, "unestimatedCount": 0, "totalVolumeM3": 1.296 },
  "items": [ { "kind": "FURNITURE", "name": "3인 소파", "roomName": "거실", "quantity": 1,
    "widthMm": 1800, "depthMm": 800, "heightMm": 900, "volumeM3": 1.296 } ] }

// 배치도 (pages는 공개 배치도와 같은 형식)
{ "pinnedAt": "2026-12-18T01:00:00", "pageCount": 1, "pages": [ { "id": "page-1", "name": "집", "wallpaper": "ivory",
  "floorPlan": null, "rooms": [], "furniture": [] } ] }
```

### 견적 적용 결정

- **비용의 뜻과 총액**: 금액은 모두 원 단위 정수(1 ~ 10억)다.

| 항목 | 뜻 | 총액 |
| --- | --- | --- |
| `baseWon` 기본 비용 | 차량·기본 인력 운임 | 포함 |
| `details` 상세 항목 | 포장·분해 조립처럼 기본 비용과 따로 값을 매긴 작업(20개까지) | 포함 |
| `fixedExtras` 확정 추가 비용 | 이 요청 조건에서 반드시 붙는 할증(계단 운반, 주말 등, 20개까지) | 포함 |
| `conditionalExtras` 조건부 추가 비용 | 적어 둔 `condition`이 생길 때만 받는 비용(20개까지, 조건 필수) | **제외**, 따로 표시 |

  **비교 기준 총액** `totalWon = baseWon + Σdetails + ΣfixedExtras`. 화면도 확인한 `totalWon`을 보내며, 서버 계산과 다르면 `400 OFFER_TOTAL_400`으로 저장하지 않는다. 저장·응답은 서버가 계산한 값이다.
- **차량·인원·서비스**: `vehicleSize`는 `TON_1`·`TON_2_5`·`TON_3_5`·`TON_5`·`TON_8`·`TON_11`, `vehicleCount` 1~10, `crewCount` 1~30. 차량 규모는 업체가 고르며 이삿짐 부피에서 환산하지 않는다. `includedServices`는 총액에 포함된 부가 서비스로 13단계 `serviceOptions` 코드다.
- **유효기간과 모집 마감**: `validUntilDate`(KST 날짜)는 오늘 ~ 이사 예정일이고 그날 23:59:59 KST까지 유효하다(`validUntil`은 UTC). 요청의 `closesAt`과 별개라 모집이 끝나도 유효기간이 남으면 유효하다.
- **두 가지 상태**: 요청 상태 `request.status`(`OPEN`·`CLOSED`·`CANCELLED`)와 견적 상태 `state`(`VALID`·`EXPIRED`·`WITHDRAWN`, 18단계부터 `MATCHED`·`CLOSED`)를 따로 준다. 만료는 저장하지 않고 조회 시각으로 계산한다. 원문의 `RECEIVED`는 신규 요청 목록, `CLOSED`는 요청 상태가 대신한다.
- **요청·업체마다 견적 하나**: 업체 행을 잠근 뒤 확인하고 DB `UK(request_id, company_id)`가 한 번 더 막는다. 같은 `submitKey`(UUID) 재시도는 마감 뒤라도 처음 낸 견적을 돌려주고, 다른 키면 `409 OFFER_DUPLICATE_409`다.
- **상태별 허용 작업**: 기존 명세에 수정·철회 조건이 없어 아래처럼 정했다.

| 작업 | 요청 `OPEN`·마감 전 | 요청 `CLOSED` | 요청 `CANCELLED` | 철회한 견적 |
| --- | --- | --- | --- | --- |
| 신규 제출 | 대상 업체만 | `409 OFFER_CLOSED_409` | `409 OFFER_CLOSED_409` | `409 OFFER_DUPLICATE_409` |
| 수정 | 가능(만료 견적도 새 기간으로) | `409 OFFER_CLOSED_409` | `409 OFFER_CLOSED_409` | `409 OFFER_STATE_409` |
| 철회 | 가능 | 가능 | `409 QUOTE_STATE_409` | `200` 그대로(멱등) |

  18단계에서 매칭이 확정된 요청의 견적(`MATCHED`·`CLOSED`)은 수정·철회가 모두 `409 OFFER_STATE_409`다.

  모집이 끝난 뒤 금액을 바꾸면 비교하던 조건이 흔들리므로 수정은 막고, 이행할 수 없는 견적이 남지 않도록 철회는 허용한다. 철회는 되돌리거나 다시 제출할 수 없다.
- **수정과 이력**: 내용 전체와 화면이 본 `revision`을 보낸다. 그 사이 바뀌었으면 `409 OFFER_REVISION_409`, 지금과 같은 내용이면 이력을 늘리지 않고 그대로 돌려준다. 제출·수정·철회마다 그때의 내용 전체를 `quote_offer_revision`에 남긴다.

### 견적 API

| 기능 | 메서드·경로 | 성공 |
| --- | --- | --- |
| 제출 | `POST /api/partner/quote-requests/{requestId}/offers` | `200`, `{ submitKey, offer }` |
| 내 견적 목록 | `GET /api/partner/quote-offers?state=&page=&size=` | `200`, 최근 변경 순 페이지 |
| 내 견적 상세 | `GET /api/partner/quote-offers/{offerId}` | `200` |
| 수정 | `PUT /api/partner/quote-offers/{offerId}` | `200`, `{ revision, offer }` |
| 철회 | `POST /api/partner/quote-offers/{offerId}/withdraw` | `200`, `{ reason? }` |
| 변경 이력 | `GET /api/partner/quote-offers/{offerId}/revisions` | `200`, 최근 순 |

```json
// POST .../offers
{ "submitKey": "4f7c…(UUID)",
  "offer": { "baseWon": 800000, "details": [ { "name": "포장", "amountWon": 150000 } ],
    "fixedExtras": [ { "name": "계단 운반", "amountWon": 50000 } ], "totalWon": 1000000,
    "conditionalExtras": [ { "name": "사다리차", "amountWon": 120000, "condition": "엘리베이터 사용 불가 시" } ],
    "includedServices": ["FULL_PACKING"], "vehicleSize": "TON_5", "vehicleCount": 1, "crewCount": 3,
    "validUntilDate": "2026-12-28" } }

// 견적 (제출·상세·수정·철회 응답)
{ "id": 31, "request": { "id": 21, "status": "OPEN", "fromRegion": "SEOUL", "toRegion": "GYEONGGI",
    "moveDate": "2027-03-01", "moveType": "HOME", "closesAt": "2026-12-21T01:00:00" },
  "state": "VALID", "revision": 1, "editable": true, "withdrawable": true,
  "baseWon": 800000, "details": [ { "name": "포장", "amountWon": 150000 } ],
  "fixedExtras": [ { "name": "계단 운반", "amountWon": 50000 } ], "totalWon": 1000000,
  "conditionalExtras": [ { "name": "사다리차", "amountWon": 120000, "condition": "엘리베이터 사용 불가 시" } ],
  "includedServices": ["FULL_PACKING"], "transport": { "vehicleSize": "TON_5", "vehicleCount": 1, "crewCount": 3 },
  "validUntilDate": "2026-12-28", "validUntil": "2026-12-28T14:59:59",
  "submittedAt": "2026-12-19T01:00:00", "updatedAt": "2026-12-19T01:00:00" }

// 목록 content[]
{ "id": 31, "request": { "id": 21, "...": "위와 같음" }, "state": "VALID", "revision": 1, "totalWon": 1000000,
  "validUntil": "2026-12-28T14:59:59", "submittedAt": "2026-12-19T01:00:00", "updatedAt": "2026-12-19T01:00:00" }

// 변경 이력 []
{ "revision": 1, "changeType": "SUBMITTED", "totalWon": 1000000, "createdAt": "2026-12-19T01:00:00",
  "content": { "price": { "baseWon": 800000, "details": [], "fixedExtras": [] },
    "transport": { "...": "위와 같음" }, "terms": { "includedServices": [], "conditionalExtras": [] },
    "validUntilDate": "2026-12-28" } }
```

요청 상세에는 이미 낸 견적이 있으면 `myOffer: { id, state }`가 붙는다. 값이 없는 항목(`myOffer`·`withdrawnAt`·`withdrawReason`)은 `null`이다.

다른 업체의 견적은 존재 여부·개수·금액을 포함해 어떤 업체용 응답에도 담지 않는다.

### 견적 오류

| HTTP | 코드 | 조건 |
| --- | --- | --- |
| `400` | `COMMON_400` | 금액·개수·코드·길이·`submitKey` 형식, 조건부 비용의 발생 조건 누락 |
| `400` | `OFFER_TOTAL_400` | `totalWon`이 서버 계산과 다름 |
| `400` | `OFFER_VALIDITY_400` | 유효기간이 오늘보다 이르거나 이사일보다 늦음 |
| `403` | `AUTH_PARTNER_403` / `PARTNER_SUSPENDED` | 업체 회원이 아님 / 이용 정지(정지 전 발급 토큰 포함) |
| `404` | `QUOTE_404` / `OFFER_404` | 대상이 아닌 요청 / 본인 업체 견적이 아님 |
| `409` | `OFFER_DUPLICATE_409` | 이미 낸 요청에 다른 `submitKey`로 제출 |
| `409` | `OFFER_CLOSED_409` | 모집이 끝난 요청에 제출·수정 |
| `409` | `OFFER_STATE_409` | 철회한 견적 수정 |
| `409` | `OFFER_REVISION_409` | 다른 곳에서 먼저 수정함 |
| `409` | `QUOTE_STATE_409` | 취소된 요청의 견적 철회 |

## 17단계 사용자 견적 비교 계약 (확장)

### 받은 견적 적용 결정

- **권한**: 견적 요청을 볼 수 있는 프로젝트 참여자(OWNER·EDITOR·VIEWER)만 본다. 서버가 요청이 경로의 프로젝트에 속하는지, 견적이 그 요청에 속하는지 매번 확인한다. 참여자가 아닌 업체는 자기 견적이라도 이 경로로 볼 수 없다.
- **공개 범위**: 업체 이름·평점과 견적 내용만 준다. 사업자 번호·연락처·담당자·심사 문서·변경 이력·제출 키·철회 사유는 담지 않는다. `company.id`는 업체 프로필(20단계)을 여는 데 쓴다.
- **평점**: 20단계부터 `company.rating`은 그 업체에 남아 있는 리뷰의 평균(소수 첫째 자리), `company.reviewCount`는 같은 리뷰의 수다. 리뷰가 없으면 `null`(평점 없음)과 `0`이며 임의 값을 넣지 않는다.
- **두 가지 상태**: `requestStatus`는 요청의 모집 상태, 견적의 `state`(`VALID`·`EXPIRED`·`WITHDRAWN`)는 견적 자체의 상태다. 모집이 끝나도 유효기간이 남은 견적은 `VALID`다. 만료·철회한 견적도 지우지 않고 목록에 남기며 `stateCounts`로 개수를 나눠 준다. 철회 시각은 `withdrawnAt`(아니면 `null`)이다.
- **가격 통계**: `stats`의 최저·최고·평균은 모두 **조회 시각에 `VALID`인 견적의 확정 총액(`totalWon`)** 한 집합에서 구한다. 만료·철회한 견적과 조건부 추가 비용은 넣지 않는다. 평균은 원 단위 반올림이다. 유효한 견적이 없으면 `validCount: 0`이고 금액은 `null`이다.
- **정렬**: `PRICE`(기본, 확정 총액 낮은 순), `SUBMITTED`(최근 제출 순, 수정은 순서를 바꾸지 않음), `RATING`(평점 높은 순, 평점 없음은 뒤). 어떤 기준이든 `MATCHED` → `VALID` → `EXPIRED` → `CLOSED` → `WITHDRAWN`으로 먼저 나누고 그 안에서 정렬한다. 값이 같으면 낮은 총액 → 먼저 제출 → 작은 ID 순이다. 평점은 화면에 보이는 평균(소수 첫째 자리)으로 비교하므로 같은 값으로 보이면 총액이 낮은 견적이 먼저다.
- **관심 견적**: 로그인한 회원마다 따로 표시하고 응답의 `favorite`도 본인 표시만 나타낸다. 견적을 볼 수 있는 참여자면 VIEWER도 자기 표시를 바꿀 수 있다. 등록·해제는 반복·동시 요청에도 결과가 같고(PK), 만료·철회한 견적의 표시도 남는다.
- **비교**: 서로 다른 견적 2~4개를 고른다. 만료·철회한 견적도 상태와 함께 준다. 하나라도 그 요청의 견적이 아니면 전체를 `404 OFFER_404`로 거절한다.

### 받은 견적 API

경로 앞부분은 `/api/projects/{projectId}/quote-requests/{requestId}`다.

| 기능 | 메서드·경로 | 성공 |
| --- | --- | --- |
| 받은 견적 목록 | `GET …/offers?sort=PRICE\|SUBMITTED\|RATING` | `200` |
| 받은 견적 상세 | `GET …/offers/{offerId}` | `200` |
| 견적 비교 | `GET …/offers/compare?offerIds=31,32` | `200`, 상세와 같은 형식의 배열(고른 순서) |
| 관심 등록·해제 | `PUT`·`DELETE …/offers/{offerId}/favorite` | `200`, `{ offerId, favorite }` |

```json
// 목록
{ "requestStatus": "OPEN", "closesAt": "2026-12-21T01:00:00",
  "stateCounts": { "matched": 0, "valid": 1, "expired": 0, "closed": 0, "withdrawn": 0 },
  "stats": { "validCount": 1, "minWon": 1000000, "maxWon": 1000000, "averageWon": 1000000 },
  "offers": [ { "id": 31, "company": { "id": 3, "name": "가온이사", "rating": 4.3, "reviewCount": 3 }, "state": "VALID", "favorite": false,
    "totalWon": 1000000, "conditionalExtraCount": 1, "includedServices": ["FULL_PACKING"],
    "transport": { "vehicleSize": "TON_5", "vehicleCount": 1, "crewCount": 3 },
    "validUntilDate": "2026-12-28", "validUntil": "2026-12-28T14:59:59",
    "submittedAt": "2026-12-19T01:00:00", "updatedAt": "2026-12-19T01:00:00", "withdrawnAt": null } ] }

// 상세. 목록 항목에서 conditionalExtraCount 대신 비용 내역을 담는다. revision은 업체를 선택할 때 보낸다
{ "id": 31, "company": { "id": 3, "name": "가온이사", "rating": null, "reviewCount": 0 }, "state": "VALID", "revision": 1, "favorite": false,
  "baseWon": 800000, "details": [ { "name": "포장", "amountWon": 150000 } ],
  "fixedExtras": [ { "name": "계단 운반", "amountWon": 50000 } ], "totalWon": 1000000,
  "conditionalExtras": [ { "name": "사다리차", "amountWon": 120000, "condition": "엘리베이터 사용 불가 시" } ],
  "...": "나머지는 목록과 같음" }
```

### 받은 견적 오류

| HTTP | 코드 | 조건 |
| --- | --- | --- |
| `403` / `404` | 프로젝트 조회와 같음 | 참여자가 아님 |
| `404` | `QUOTE_404` | 그 프로젝트의 요청이 아님 |
| `404` | `OFFER_404` | 그 요청이 받은 견적이 아님 |
| `400` | `COMMON_400` | 비교할 견적이 2~4개가 아님, 알 수 없는 `sort` |

## 18단계 이사업체 선택·매칭 계약 (확장)

### 상태와 처리 주체

원문 상태(`PENDING`·`CONFIRMED`·`CANCEL_PENDING`·`REJECTED`·`CANCELLED`·`COMPLETED`·`EXPIRED`)에 이사 진행 중인 `IN_PROGRESS`를 더했다. 요청자 쪽 동작은 프로젝트 `OWNER`, 업체 쪽 동작은 선택된 업체의 관리 회원만 한다.

| 동작(`actions`) | 할 수 있는 쪽 | 이전 → 이후 | 함께 바뀌는 것 |
| --- | --- | --- | --- |
| 선택 | 요청자 | 없음 → `PENDING` | 견적 조건을 매칭에 고정. 요청·견적 상태는 그대로 |
| `CANCEL_SELECTION` | 요청자 | `PENDING` → `CANCELLED` | 없음 |
| `ACCEPT` | 업체 | `PENDING` → `CONFIRMED` | 요청 `MATCHED`, 선택 견적 `MATCHED`, 나머지 제출 견적 `CLOSED` |
| `REJECT` | 업체 | `PENDING` → `REJECTED` | 없음 |
| `REQUEST_CANCEL` | 양쪽 | `CONFIRMED` → `CANCEL_PENDING` | 없음 |
| `ACCEPT_CANCEL` | 취소를 요청받은 쪽 | `CANCEL_PENDING` → `CANCELLED` | 요청 `CANCELLED`, 선택 견적 `CLOSED` |
| `REJECT_CANCEL` | 취소를 요청받은 쪽 | `CANCEL_PENDING` → `CONFIRMED` | 없음 |
| `START` | 업체 | `CONFIRMED` → `IN_PROGRESS` | 없음 |
| `COMPLETE` | 업체 | `IN_PROGRESS` → `COMPLETED` | 없음 |
| (자동) | — | `PENDING` → `EXPIRED` | 선택한 견적의 유효기간이 지나거나 업체가 견적을 철회함 |

응답의 `actions`는 보는 사람이 지금 할 수 있는 동작이다. 화면은 이 값으로 버튼을 보이고 서버는 같은 표로 다시 검사한다. `EDITOR`·`VIEWER`에게는 비어 있다.

### 매칭 적용 결정

- **선택 조건**: 요청이 `OPEN`·`CLOSED`이고 그 요청이 받은 `VALID` 견적이며 업체가 이용 정지가 아니어야 한다. 상세·비교 응답의 `revision`을 `offerRevision`으로 보내고, 그 사이 견적이 바뀌었으면 `409 OFFER_REVISION_409`로 막아 최신 견적을 다시 확인하게 한다.
- **고정한 조건**: 선택할 때 견적 버전·총액·비용 항목·포함 서비스·차량·인원·조건부 비용·유효기간을 매칭에 옮겨 적는다. 이후 업체가 견적을 고쳐도 매칭은 이 값으로 확정하고 보여 준다.
- **답을 기다리는 동안**: 다른 업체는 모집이 끝나기 전까지 견적을 내고 고칠 수 있다. 업체가 선택된 견적을 철회하면 매칭은 바로 `EXPIRED`(`OFFER_WITHDRAWN`)다. 선택 당시 유효기간이 지나면 수락할 수 없고 `EXPIRED`(`OFFER_EXPIRED`)가 된다(조회할 때와 1분마다 정리). 요청자가 견적 요청을 취소하면 `CANCELLED`(`REQUEST_CANCELLED`)다.
- **다시 선택**: 거절·선택 취소·만료로 끝나면 같은 요청의 `VALID` 견적에서 바로 다시 고를 수 있다. 업체가 거절한 견적만 다시 고를 수 없다.
- **확정 뒤 취소**: 원문대로 양측이 동의해야 한다. 취소 요청에는 사유가 필요하고, 거절되면 확정으로 돌아가며 다시 요청할 수 있다. 취소가 확정되면 요청도 `CANCELLED`로 끝나고 마감한 견적은 되살리지 않는다. 다시 모집하려면 15단계 재요청을 쓴다. 이사를 시작한 뒤에는 취소할 수 없다.
- **진행·완료 처리**: 원문에 주체가 없어 현장에서 작업하는 업체가 처리하도록 정했다. 이사일과 시각은 서버에서 제한하지 않는다.
- **하나만 확정**: 프로젝트마다 진행 중이거나 완료한 매칭은 하나다. 선택은 프로젝트 → 요청 행을, 그 밖의 동작은 (업체 →) 요청 행을 잠가 한 줄로 세우고, 상태 변경 UPDATE는 이전 상태를 조건으로 건다. DB의 `UK(occupied_project_id)`가 마지막으로 막는다.
- **재시도**: 선택은 같은 `selectKey`면 처음 만든 매칭을, 나머지 동작은 같은 쪽이 이미 마친 동작이면 지금 상태를 `200`으로 돌려준다.
- **다른 기능과의 관계**: `PENDING` 이후 매칭이 있으면 새 견적 요청 작성·게시·재요청이 `409 MATCH_ACTIVE_409`다. 완료 전 매칭이 있으면 프로젝트를 지울 수 없다. 확정된 요청은 견적 요청 취소로 끝낼 수 없다(`409 QUOTE_STATE_409`).
- **이용 정지된 업체**: 정지되면 모든 업체 동작과 연락처 조회가 막힌다(`403 PARTNER_SUSPENDED`). 답을 기다리던 선택은 요청자가 취소할 수 있다. 확정 뒤에는 업체가 답할 수 없어 정지가 풀리거나 운영팀이 처리할 때까지 취소가 확정되지 않는다.

### 정보 공개 조건

| 정보 | 볼 수 있는 사람 | 상태 |
| --- | --- | --- |
| 업체 대표자명·연락처 | 프로젝트 `OWNER` | `CONFIRMED`·`CANCEL_PENDING`·`IN_PROGRESS`·`COMPLETED` |
| 요청자 연락처, 출발지·도착지 상세 주소, 현장 배치도 | 확정된 업체 | 위와 같음 |

요청할 때마다 업체·매칭 상태·프로젝트 삭제 여부를 다시 확인한다. 조건에 맞지 않으면 `403 MATCH_CONTACT_403`이고 다른 업체의 매칭은 `404 MATCH_404`다. 매칭 목록·상세·이력에는 담지 않는다. 회원 정보에 전화번호가 없어 요청자 연락처는 선택할 때 받으며, 매칭이 완료 없이 끝나면 지운다. 현장 배치도는 견적 요청을 게시할 때 고정한 배치다.

### 매칭 API

| 기능 | 메서드·경로 | 권한 |
| --- | --- | --- |
| 업체 선택 | `POST /api/projects/{projectId}/quote-requests/{requestId}/matches` | OWNER |
| 내 매칭 목록 | `GET /api/matches?state=&sort=&page=&size=` | 로그인 회원(소유한 프로젝트) |
| 프로젝트 매칭 목록 | `GET /api/projects/{projectId}/matches?state=&sort=&page=&size=` | 참여자 |
| 매칭 상세·이력 | `GET /api/projects/{projectId}/matches/{matchId}` | 참여자 |
| 업체 연락처 | `GET /api/projects/{projectId}/matches/{matchId}/contact` | OWNER |
| 선택 취소 | `POST /api/projects/{projectId}/matches/{matchId}/cancel-selection` | OWNER |
| 취소 요청 / 수락 / 거절 | `POST …/matches/{matchId}/cancel-request`, `…/cancel-request/accept`, `…/cancel-request/reject` | OWNER |
| 받은 매칭 목록 | `GET /api/partner/matches?state=&sort=&page=&size=` | 업체 |
| 받은 매칭 상세·이력 | `GET /api/partner/matches/{matchId}` | 선택된 업체 |
| 고객 연락처·상세 주소 | `GET /api/partner/matches/{matchId}/contact` | 확정된 업체 |
| 현장 배치도 | `GET /api/partner/matches/{matchId}/layout` | 확정된 업체, 미첨부면 `data` 없음 |
| 수락 / 거절 | `POST /api/partner/matches/{matchId}/accept`, `…/reject` | 선택된 업체 |
| 취소 요청 / 수락 / 거절 | `POST /api/partner/matches/{matchId}/cancel-request`, `…/cancel-request/accept`, `…/cancel-request/reject` | 선택된 업체 |
| 이사 시작 / 완료 | `POST /api/partner/matches/{matchId}/start`, `…/complete` | 선택된 업체 |

모두 `200`이고 변경 동작은 바뀐 매칭 상세를 돌려준다. `state`는 여러 번 줄 수 있고(`state=REJECTED&state=CANCELLED`) 비우면 전체다. `sort`는 `RECENT`(기본, 최근 변경 순)·`MOVE_DATE`(이사일 순)다. `reject`·`cancel-request/reject`의 `{ reason? }`은 선택, `cancel-request`의 `{ reason }`은 필수이며 255자까지다.

```json
// POST …/matches
{ "selectKey": "4f7c…(UUID)", "offerId": 31, "offerRevision": 1, "contactName": "고객", "contactPhone": "010-0000-0000" }

// 매칭 상세. 업체에는 projectId가 null이다
{ "id": 41, "projectId": 7, "requestId": 21, "offerId": 31, "company": { "id": 3, "name": "가온이사", "rating": null, "reviewCount": 0 },
  "offer": { "revision": 1, "baseWon": 800000, "details": [], "fixedExtras": [], "totalWon": 800000, "conditionalExtras": [],
    "includedServices": ["FULL_PACKING"], "transport": { "vehicleSize": "TON_5", "vehicleCount": 1, "crewCount": 3 },
    "validUntilDate": "2026-12-28", "validUntil": "2026-12-28T14:59:59" },
  "move": { "fromRegion": "SEOUL", "toRegion": "GYEONGGI",
    "originCondition": { "floor": 12, "elevator": true, "parking": "AVAILABLE" },
    "destinationCondition": { "floor": 3, "elevator": false, "parking": "LIMITED" },
    "schedule": { "moveDate": "2027-03-01", "preferredTime": "MORNING" },
    "services": { "moveType": "HOME", "serviceOptions": ["FULL_PACKING"] }, "memo": "피아노 있음",
    "includeInventory": true, "attachLayout": true },
  "state": "CANCEL_PENDING", "actions": ["ACCEPT_CANCEL", "REJECT_CANCEL"],
  "cancelRequest": { "requestedBy": "REQUESTER", "status": "PENDING", "reason": "일정 변경", "requestedAt": "2026-12-19T05:00:00" },
  "selectedAt": "2026-12-19T01:00:00", "confirmedAt": "2026-12-19T02:00:00", "startedAt": null, "completedAt": null,
  "closedAt": null, "closeReason": null, "rejectReason": null,
  "history": [ { "type": "SELECT", "state": "PENDING", "actor": "REQUESTER", "reason": null, "createdAt": "2026-12-19T01:00:00" } ] }

// 목록 content[]. projectId·projectName은 요청자 목록에만 있다
{ "id": 41, "projectId": 7, "projectName": "새집 이사", "requestId": 21, "state": "CONFIRMED", "companyName": "가온이사",
  "totalWon": 800000, "fromRegion": "SEOUL", "toRegion": "GYEONGGI", "moveDate": "2027-03-01", "preferredTime": "MORNING",
  "moveType": "HOME", "offerValidUntil": "2026-12-28T14:59:59", "selectedAt": "2026-12-19T01:00:00",
  "confirmedAt": "2026-12-19T02:00:00", "updatedAt": "2026-12-19T02:00:00", "closeReason": null }

// 업체 연락처 (요청자)
{ "companyName": "가온이사", "representativeName": "대표", "phone": "010-0000-0000" }

// 고객 연락처·상세 주소 (업체)
{ "name": "고객", "phone": "010-0000-0000",
  "origin": { "postalCode": "06236", "address": "…", "addressDetail": "…", "regionCode": "SEOUL" },
  "destination": { "postalCode": "13529", "address": "…", "addressDetail": null, "regionCode": "GYEONGGI" } }
```

`closeReason`: `REJECTED`·`SELECTION_CANCELLED`·`REQUEST_CANCELLED`·`OFFER_WITHDRAWN`·`OFFER_EXPIRED`·`CANCEL_AGREED`. `history[].type`은 `SELECT`, 위 동작 이름 또는 자동 종료 이유다. `cancelRequest.requestedBy`와 `history[].actor`는 `REQUESTER`(요청자)·`COMPANY`(업체)이며, 자동으로 끝난 기록의 `actor`는 `null`이다.

### 매칭 오류

| HTTP | 코드 | 조건 |
| --- | --- | --- |
| `400` | `COMMON_400` | `selectKey`·연락처 형식, 취소 사유 누락, 알 수 없는 `state`·`sort` |
| `403` | `PROJECT_403` | 참여자가 아님, OWNER가 아닌 참여자의 변경·연락처 조회 |
| `403` | `AUTH_PARTNER_403` / `PARTNER_SUSPENDED` | 업체 회원이 아님 / 이용 정지 |
| `403` | `MATCH_CONTACT_403` | 확정 전이거나 취소·거절·만료된 매칭의 연락처·배치도 |
| `404` | `MATCH_404` / `QUOTE_404` / `OFFER_404` | 본인 매칭이 아님 / 그 프로젝트의 요청이 아님 / 그 요청의 견적이 아님 |
| `409` | `MATCH_ACTIVE_409` | 이미 선택했거나 확정·완료한 업체가 있음 |
| `409` | `MATCH_STATE_409` | 지금 상태에서 할 수 없는 동작(다른 쪽이 먼저 처리함) |
| `409` | `MATCH_OFFER_409` | 만료·철회·거절된 견적이거나 업체가 이용 정지됨 |
| `409` | `OFFER_REVISION_409` | 확인한 뒤 견적이 바뀜 |
| `409` | `QUOTE_STATE_409` | 선택할 수 없는 상태의 요청 |

## 19단계 견적·매칭 알림 계약 (확장)

### 알림 종류와 이동 화면

원문에 견적·매칭 알림 명세가 없어 팀 적용 결정으로 정한다. 업체는 관리 회원, 요청자는 프로젝트 `OWNER`가 받는다. 업체를 고르고 매칭을 바꿀 수 있는 사람이 소유자뿐이라 `EDITOR`·`VIEWER`에게는 보내지 않는다.

| `type` | 사건 | 받는 사람 | `target.screen` |
| --- | --- | --- | --- |
| `QUOTE_REQUEST_RECEIVED` | 견적 요청 게시 | 15단계 대상 업체 전체 | `PARTNER_REQUEST` |
| `QUOTE_REQUEST_CLOSED` | 모집 마감 시각이 지나 `CLOSED`가 됨 | 요청자 | `QUOTE_REQUEST` |
| `OFFER_RECEIVED` | 업체의 신규 견적 제출(수정은 제외) | 요청자 | `OFFER` |
| `OFFER_EXPIRED` | 개별 견적의 유효기간이 지남 | 낸 업체 / 요청자 | `PARTNER_OFFER` / `OFFER` |
| `MATCH_REQUESTED` | 요청자가 업체를 선택 | 선택된 업체 | `PARTNER_MATCH` |
| `MATCH_ACCEPTED`·`MATCH_REJECTED` | 업체의 수락·거절 | 요청자 | `MATCH` |
| `MATCH_CANCEL_REQUESTED`·`MATCH_CANCEL_REJECTED` | 확정 뒤 취소 요청·거절 | 상대 당사자 | `MATCH` 또는 `PARTNER_MATCH` |
| `MATCH_CANCELLED` | 선택 취소, 견적 요청 취소, 견적 철회, 취소 동의 | 상대 당사자 | `MATCH` 또는 `PARTNER_MATCH` |
| `MATCH_EXPIRED` | 답을 받기 전에 선택한 견적의 유효기간이 지남 | 양쪽 | `MATCH`, `PARTNER_MATCH` |
| `MATCH_STARTED`·`MATCH_COMPLETED` | 업체의 이사 시작·완료 처리 | 요청자 | `MATCH` |
| `MOVE_REMINDER` | 확정된 이사의 예정일이 다가옴 | 양쪽 | `MATCH`, `PARTNER_MATCH` |

| `target.screen` | 화면 | 채워지는 ID |
| --- | --- | --- |
| `QUOTE_REQUEST` | 요청자의 견적 요청 상세 | `projectId`, `requestId` |
| `OFFER` | 받은 견적 상세 | `projectId`, `requestId`, `offerId` |
| `MATCH` | 요청자의 매칭 상세 | `projectId`, `matchId` |
| `PARTNER_REQUEST` / `PARTNER_OFFER` / `PARTNER_MATCH` | 업체 콘솔의 요청 / 견적 / 매칭 상세 | `requestId` / `offerId` / `matchId` |

### 알림 적용 결정

- **저장이 먼저**: 알림은 상태를 바꾼 트랜잭션에서 수신자마다 저장한다. 상태 변경이 되돌려지면 알림도 남지 않는다. 접속하지 않았거나 실시간 전송에 실패해도 목록에서 볼 수 있다.
- **중복 방지**: `UK(수신자, 종류, 사건 키)`로 한 번만 저장한다. 사건 키는 요청 ID, 견적 ID, 매칭 이력 ID, `견적 ID + 유효기간`, `매칭 ID + 이사일`이다. 같은 요청의 재시도, 겹친 실행, 스케줄러 재실행에도 늘지 않는다.
- **마감과 만료**: 요청의 모집 마감과 개별 견적의 만료는 따로 알린다. 만료는 1분마다 지난 24시간을 확인한다. 업체가 유효기간을 늘린 견적이 다시 만료되면 새 사건이다. 업체의 답을 기다리던 견적은 `MATCH_EXPIRED`로만 알리고, 취소·확정된 요청의 견적은 알리지 않는다.
- **이사 리마인드**: 시각 명세가 없어 이사 예정일 **1일 전 09:00(한국 시간)** 으로 정했다. `MOVE_REMINDER_DAYS_BEFORE`, `MOVE_REMINDER_TIME`으로 바꾼다. 그날 안이면 늦게 확정된 이사에도 보낸다. 보내기 직전에 요청 행을 잠그고 매칭이 `CONFIRMED`인지와 이사일을 다시 확인한다.
- **개인정보**: 본문에는 업체 이름, 시·도, 이사일, 견적 총액만 담고 요청자 이름·연락처·주소·취소 사유는 담지 않는다. 업체 알림에는 `projectId`도 없다. 알림을 받았다는 사실이 접근 권한을 주지 않으며, 이동한 화면의 API가 지금 권한을 다시 확인한다.
- **이용 정지된 업체**: 새 요청 알림은 받지 않고 이미 진행 중인 매칭의 알림은 받는다. 정지 중에도 알림 목록은 볼 수 있지만 업체 콘솔 화면은 열리지 않는다.

### 알림 API

모두 로그인 회원 본인의 알림만 다룬다. 수신자 ID는 요청에서 받지 않는다.

| 기능 | 메서드·경로 | 응답 `data` |
| --- | --- | --- |
| 목록(최근 순) | `GET /api/notifications?unreadOnly=false&before=&size=20` | `{ content, nextBefore }` |
| 미확인 개수 | `GET /api/notifications/unread-count` | `{ count }` |
| 읽음 | `POST /api/notifications/{notificationId}/read` | 남은 `{ count }` |
| 본 것까지 모두 읽음 | `POST /api/notifications/read-all` `{ upToId }` | 남은 `{ count }` |
| 실시간 수신 | `GET /api/notifications/stream` (`text/event-stream`) | 아래 참고 |

`before`에는 앞 응답의 `nextBefore`를 보낸다. `nextBefore`가 `null`이면 마지막이다. `size`는 1~100이다. 이미 읽은 알림을 다시 읽어도 `200`이다. `upToId`는 화면에서 본 가장 큰 알림 ID이며, 그 뒤에 온 알림은 읽지 않은 채로 남는다.

```json
// 목록 content[]. createdAt은 UTC
{ "id": 91, "type": "MATCH_ACCEPTED", "title": "업체가 매칭을 수락했어요", "body": "가온이사 · 이사가 확정됐어요.",
  "target": { "screen": "MATCH", "projectId": 7, "requestId": null, "offerId": null, "matchId": 41 },
  "read": false, "createdAt": "2026-12-20T02:00:00" }
```

### 실시간 수신

기존 AI 답변과 같은 SSE를 쓴다. `Authorization` 헤더가 필요하므로 화면은 `EventSource` 대신 `fetch`로 읽는다.

| 이벤트 | `data` | 화면 처리 |
| --- | --- | --- |
| `ready` | `{}` | 구독이 시작됨. 목록과 미확인 개수를 다시 읽어 끊긴 동안의 알림을 채운다 |
| `notification` | 목록의 알림 한 건과 같은 형식 | `id`로 중복을 거르고 미확인 개수를 다시 읽는다 |
| 주석 `ping` | — | 25초마다 연결 유지 |

- 저장을 커밋한 뒤에만 보낸다. 전송 순서는 보장하지 않으므로 화면은 `id` 순으로 정렬한다.
- 서버는 Access Token 유효 시간(3분)마다 연결을 끊는다. 화면은 새 토큰으로 다시 연결한다. 회원마다 동시에 10개까지 열 수 있고, 넘으면 가장 오래된 연결을 끊는다.
- 연결 정보는 서버 메모리에 있어 서버 한 대를 전제로 한다. 여러 대로 늘릴 때는 공동 편집과 함께 브로커를 검토한다([Phase 0 결정](13_PHASE0_DECISIONS.md)).

### 알림 오류

| HTTP | 코드 | 조건 |
| --- | --- | --- |
| `400` | `COMMON_400` | `before`·`size`·`upToId` 형식 |
| `401` | `COMMON_401` | 로그인하지 않음 |
| `404` | `NOTIFICATION_404` | 없거나 다른 회원의 알림 |

## 워크스페이스 공동 편집 계약 (WebSocket)

REQ-FUNC-009(공동 편집)와 010(참여자 상태)의 계약이다. STOMP와 SockJS 없이 WebSocket 위에서 JSON 텍스트 메시지를 주고받는다. 이유는 [결정 기록](13_PHASE0_DECISIONS.md)에 있다.

### 연결

| 항목 | 내용 |
| --- | --- |
| 경로 | `GET /api/workspaces/{projectId}/socket` (WebSocket 업그레이드) |
| 인증 | `Sec-WebSocket-Protocol: naisa, naisa.jwt.{Access Token}`. 가입을 마친 회원만 연결한다 |
| JWT 만료 | 업그레이드 필터에서 검증하고 만료·역할 변경 시 `4403`으로 닫는다. 메시지 수신 시점과 프로젝트 잠금 획득 직후 모두 만료를 확인하므로 잠금을 기다리는 동안 만료된 편집도 저장하지 않는다 |
| 권한 | OWNER·EDITOR는 편집, VIEWER는 받기만 한다 |
| Origin | `naisa.frontend-base-url`과 같아야 한다 |
| 연결 거절 | `401` 비로그인, `403` 가입 미완료·비참여자·다른 Origin, `404` 없거나 삭제된 프로젝트 |

브라우저는 연결이 거절된 이유를 알 수 없다. 화면은 `GET /api/projects/{projectId}`를 호출해 로그인이 풀렸는지, 권한이 없는지 확인한다.

### 화면 → 서버

| `type` | 필드 | 뜻 |
| --- | --- | --- |
| `edit` | `eventId`(UUID), `operations`(1~2,000개) | 편집. 모두 반영되거나 모두 거절된다 |
| `look` | `pageId` | 지금 보고 있는 페이지 |
| `renamed` | 없음 | `PUT /api/projects/{projectId}`로 이름을 바꿔 저장했음. 소유자가 보낸 것만 처리하고 다른 필드는 무시한다 |
| `ping` | 없음 | 20초마다 보내는 연결 확인 |

### 서버 → 화면

| `type` | 필드 | 뜻 |
| --- | --- | --- |
| `init` | `connectionId`, `seq`, `role`, `pages`, `name` | 연결 직후의 전체 상태. `name`은 워크스페이스(프로젝트) 이름 |
| `edit` | `seq`, `eventId`, `operations` | 저장된 편집. 보낸 사람을 포함한 모두가 같은 순서로 받는다 |
| `ack` | `eventId` | 이미 저장한 편집을 다시 받음 |
| `reject` | `eventId`, `message` | 저장할 수 없는 편집. 보낸 사람만 받는다 |
| `participants` | `participants[{connectionId, userId, displayName, pageId}]` | 접속자 전체. 바뀔 때마다 보낸다 |
| `project` | `name` | 워크스페이스 이름이 바뀜. `renamed`를 받으면 저장된 이름을 읽어 보낸 사람을 포함한 모두에게 보낸다 |
| `pong` | 없음 | `ping`의 응답 |

이름은 배치 문서가 아니라 프로젝트 정보라 `edit`로 전하지 않는다. 서버는 화면이 보낸 이름을 믿지 않고 저장된 이름만 알리며,
`renamed`를 보낸 사람이 더는 열 수 없으면 `4403`으로 닫는다. 끊긴 동안 바뀐 이름은 다시 연결할 때 `init`의 `name`으로 맞춘다.

### 편집(`operations`)

```json
{
  "type": "edit",
  "eventId": "0a69ef43-a2c5-46e1-bb98-6e7eb5310c64",
  "operations": [
    {
      "type": "set",
      "target": "furniture",
      "pageId": "page-1",
      "id": "sofa-1",
      "value": { "x": 1200, "z": 800 }
    }
  ]
}
```

| `type` | 동작 |
| --- | --- |
| `insert` | `value`를 `after` 항목 뒤에 넣는다. `after`가 없거나 `null`이면 맨 앞, `after` 항목을 찾을 수 없으면(빈 문자열 포함) 맨 뒤다. 같은 ID가 이미 있으면 무시한다 |
| `set` | `value`에 있는 속성만 바꾼다. 값이 `null`이면 그 속성을 지운다 |
| `remove` | 항목을 지운다. 마지막 남은 페이지는 지우지 않는다 |

`target`은 `page`, `room`, `furniture`다. 같은 속성을 동시에 고치면 서버에 나중에 도착한 값이 남는다. 다른 사람이 이미 지운 항목의 편집은 오류 없이 버린다.

| 필드 | 필요할 때 | 조건 |
| --- | --- | --- |
| `type`, `target`, `pageId` | 항상 | 페이지가 대상이면 `pageId`가 그 페이지, 방·가구면 속한 페이지의 ID다 |
| `id` | 방·가구의 `set`, `remove` | 대상 항목의 ID. `insert`는 `value.id`를 쓴다 |
| `value` | `insert`, `set` | 페이지 `insert`는 `value.id`가 `pageId`와 같아야 한다 |

`set`으로 `id`는 바꿀 수 없고, 페이지의 `rooms`, `furniture`도 바꿀 수 없다(방·가구 편집으로 바꾼다). 이 조건을 어기거나 형식이 맞지 않으면 그 메시지의 편집 전체를 거절한다.

한 메시지의 `operations`는 1~2,000개다. 페이지는 50개, 한 페이지의 방은 100개, 가구는 500개까지다. 페이지 수는 한 메시지의 편집을 모두 적용한 뒤 확인하므로, 클라이언트가 편집을 여러 메시지로 나눌 때는 지우기를 먼저 보내 중간 상태도 제한을 넘지 않게 한다. 거절을 받으면 그 뒤에 보내려고 기다리던 편집도 버린다.

페이지 하나의 JSON은 220,000자까지 저장한다. 복제하면 페이지 전체가 한 메시지에 담기므로 메시지 상한보다 작게 뒀다. 한 페이지 안에서 방끼리, 가구끼리 ID가 겹치면 거절한다.

양쪽 구현은 같은 예시 `backend/src/test/resources/workspace-operations.json`으로 검사한다. 규칙을 바꾸면 예시부터 고친다.

### 재전송과 닫힘 코드

응답을 받지 못한 편집은 다시 연결한 뒤 같은 `eventId`로 보낸다. 서버는 편집 ID를 30일 동안 보관해 한 번만 반영한다. 처음 보낸 지 7일이 지나도록 응답을 받지 못한 편집은 다시 보내지 않고 화면에서 되돌린다. 보관 기간이 지난 ID로 같은 편집이 다시 반영되는 일을 막는다.

| 코드 | 조건 | 화면 처리 |
| --- | --- | --- |
| `1008` | 로그아웃·세션 만료 | 로그인 안내. 못 보낸 편집은 화면에 유지 |
| `4403` | 역할 변경·권한 회수 | 권한을 확인한 뒤 새 역할로 다시 연결하거나 접근 불가 안내 |
| `1007`, `1009` | 읽을 수 없거나 262,144자를 넘는 메시지 | 보낸 편집을 되돌리고 다시 연결 |
| 그 외 | 네트워크 끊김, 서버 오류·재시작 | 0.5~8초 간격으로 다시 연결 |

권한은 편집할 때마다, 참여자 화면에서 역할을 바꾸거나 내보낼 때마다, 그리고 서버가 20초마다 모든 연결에 대해 확인한다. 참여자 API를 거치지 않은 권한 변경은 편집하지 않는 사람에게 최대 약 20초 뒤에 적용된다. 60초 동안 아무 메시지도 없으면 서버가 연결을 닫는다.

## 20단계 이사업체 리뷰·평점 계약 (확장)

### 리뷰 적용 결정

원문에 평점 단위와 리뷰 정책이 없어 팀 적용 결정으로 정한다.

- **작성 권한**: 이사를 마친(`COMPLETED`) 실제 매칭의 요청자(프로젝트 `OWNER`)만 쓴다. 서버가 요청자·프로젝트·매칭 상태를 확인하고, 업체는 요청에서 받지 않고 매칭에서 정한다. 요청자가 그 업체의 관리 회원이면 쓸 수 없다.
- **매칭마다 하나**: `UK(match_id)`로 막는다. 동시에 여러 번 보내도 하나만 저장되고 나머지는 `409 REVIEW_409`다.
- **평점**: 1~5점 정수다. 소수는 잘라 저장하지 않고 `400`으로 거절한다. 본문은 필수이며 1~1000자다.
- **수정·삭제**: 쓴 사람만 한다. 기간 제한은 없다. 수정해도 작성일과 업체 답변은 남고 `updatedAt`이 생긴다. 프로젝트를 지워도 리뷰는 남으며 쓴 사람은 리뷰 ID로 고치거나 지울 수 있다.
- **지운 뒤 다시 쓰기**: 지우면 리뷰와 업체 답변을 함께 삭제한다. 같은 매칭에 새 리뷰를 쓸 수 있고, 이때도 매칭마다 하나다.
- **집계**: 평균과 리뷰 수는 지금 남아 있는 그 업체의 공개 리뷰 전체에서 함께 구한다. 관리자가 숨긴 리뷰는 뺀다(21단계). 값을 따로 저장하지 않아 작성·수정·삭제가 다음 조회부터 프로필, 받은 견적, 평점순 정렬, 매칭 상세에 반영된다. 평균은 소수 첫째 자리까지 반올림하고, 리뷰가 없으면 `null`(평점 없음)이다.
- **업체 답변**: 리뷰를 받은 업체의 관리 회원만 쓰고 고친다. 리뷰마다 하나이며 답변만 지우는 기능은 없다. 이용이 정지된 업체는 조회와 답변이 모두 막힌다.
- **공개 범위**: 프로필과 리뷰는 로그인한 회원이 본다. 리뷰에는 작성자 이름·연락처·주소, 매칭·프로젝트 ID, 이사 지역·날짜를 담지 않는다. 프로필에는 대표자·연락처·사업자등록번호·사업장 주소를 담지 않는다. 승인된 업체만 보이고, 휴업·이용 정지 중에도 받은 리뷰는 보인다.
- **본문 형식**: 리뷰와 답변은 서식 없는 글이다. HTML을 해석하지 않으며 화면은 글자 그대로 보여 준다.

### 리뷰 API

| 기능 | 메서드·경로 | 권한 |
| --- | --- | --- |
| 매칭의 리뷰 | `GET /api/projects/{projectId}/matches/{matchId}/review` | 참여자 |
| 작성 | `POST /api/projects/{projectId}/matches/{matchId}/review` | OWNER, 이사 완료 |
| 수정 / 삭제 | `PUT` / `DELETE /api/reviews/{reviewId}` | 작성자 |
| 업체 프로필 | `GET /api/partner-companies/{companyId}` | 로그인 회원 |
| 업체 리뷰(최근 순) | `GET /api/partner-companies/{companyId}/reviews?page=&size=` | 로그인 회원 |
| 받은 리뷰(최근 순) | `GET /api/partner/reviews?answered=&page=&size=` | 업체 |
| 답변 작성·수정 | `PUT /api/partner/reviews/{reviewId}/answer` `{ content }` | 리뷰를 받은 업체 |

모두 `200`이다. 작성·수정·답변은 바뀐 리뷰를 돌려준다. `companyId`는 받은 견적과 매칭 상세의 `company.id`다. `answered`를 비우면 전체다.

```json
// 작성·수정 요청
{ "rating": 5, "content": "시간을 잘 지키고 꼼꼼했어요." }

// 리뷰. answer는 답하지 않았으면 null, updatedAt은 고친 적 없으면 null
{ "id": 12, "rating": 5, "content": "시간을 잘 지키고 꼼꼼했어요.",
  "answer": { "content": "이용해 주셔서 감사합니다.", "answeredAt": "2026-12-20T03:00:00", "updatedAt": null },
  "createdAt": "2026-12-20T02:00:00", "updatedAt": null }

// 매칭의 리뷰. 아직 없으면 review가 null. canWrite·canEdit은 보는 사람이 할 수 있는 일, hidden은 관리자가 숨긴 리뷰(21단계)
{ "review": null, "canWrite": true, "canEdit": false, "hidden": false }

// 업체 프로필. 지역·이사 유형·부가 서비스는 /api/partner-options의 코드
{ "id": 3, "name": "가온이사", "introduction": "꼼꼼한 포장 이사", "regions": ["SEOUL"], "moveTypes": ["HOME"],
  "serviceOptions": ["FULL_PACKING"], "rating": 4.3, "reviewCount": 3 }

// 목록: { content: [리뷰], page, size, totalElements, totalPages }
```

### 리뷰 오류

| HTTP | 코드 | 조건 |
| --- | --- | --- |
| `400` | `COMMON_400` | 평점이 1~5 정수가 아님, 본문·답변이 비었거나 1000자 초과 |
| `403` | `PROJECT_403` | 참여자가 아님, OWNER가 아닌 참여자의 작성 |
| `403` | `REVIEW_403` | 작성자가 아닌 회원의 수정·삭제, 본인이 관리하는 업체에 작성 |
| `403` | `AUTH_PARTNER_403` / `PARTNER_SUSPENDED` | 업체 회원이 아님 / 이용 정지 |
| `404` | `MATCH_404` / `REVIEW_404` / `PARTNER_COMPANY_404` | 그 프로젝트의 매칭이 아님 / 리뷰가 없거나 다른 업체의 리뷰에 답변 / 승인된 업체가 아님 |
| `409` | `REVIEW_409` | 이미 리뷰를 씀 |
| `409` | `REVIEW_STATE_409` | 이사를 마치지 않은 매칭 |

## 21단계 관리자 견적·매칭 운영 관리 계약 (확장)

### 역할별 접근 권한

| 기능 | 비로그인 | 일반 회원 | 이사업체 | 관리자(`ADMIN`) |
| --- | --- | --- | --- | --- |
| 업체·리뷰 신고 접수 | `401` | 가능 | 가능 | 가능 |
| 회원 신고 접수 | `401` | `403` | 자기를 고른 요청자만 | `403` |
| 견적·매칭 현황, 신고 처리, 리뷰 숨김, 운영 통계 | `401` | `403` | `403` | 가능 |

관리자 API는 14단계와 같이 경로(`/api/admin/**`)와 각 유스케이스에서 DB의 현재 역할을 두 번 확인한다.

### 운영 관리 적용 결정

원문에 신고와 운영 통계 정책이 없어 팀 적용 결정으로 정한다.

- **현황은 조회만**: 관리자는 견적과 매칭을 대신 바꾸지 않는다. 상태는 15~18단계의 값을 그대로 쓰고, 조회 전에 마감·만료된 요청과 매칭을 먼저 정리한다.
- **현황의 범위**: 한 번이라도 게시된 요청만 보여 준다(작성 중·게시 전 취소 제외). 프로젝트가 지워진 요청과 매칭도 운영 기록이라 남는다.
- **공개 범위**: 목록과 상세에 요청자·프로젝트 이름, 연락처, 주소, 요청 사항(`memo`), 첨부 내용을 담지 않는다. 지역은 시·도까지다. 신고 상세에만 신고자와 신고된 회원의 이름을 담고, 이메일·연락처는 담지 않는다. 업체 증빙은 14단계 신청 상세에서만 본다.
- **기간**: `from`·`to`는 한국 날짜이고 양 끝을 포함한다. 서버는 `from 00:00 KST <= 시각 < to 다음 날 00:00 KST`로 비교한다.
- **검색어 `q`**: 업체명 부분 일치다. 숫자만 적으면 번호도 찾는다(요청 목록은 요청 번호, 제출 목록은 견적·요청 번호, 매칭 목록은 매칭·요청 번호).

### 신고 상태 전이

| 이전 | 처리 `result` | 이후 | 함께 남는 것 |
| --- | --- | --- | --- |
| (없음) | 접수 | `RECEIVED` | 신고자, 대상, 사유. 리뷰면 신고한 순간의 본문 |
| `RECEIVED` | `RESOLVED`(조치함) | `RESOLVED` | 관리자, 처리 사유, 처리 시각, 감사 로그 `REPORT_RESOLVE` |
| `RECEIVED` | `DISMISSED`(기각) | `DISMISSED` | 관리자, 처리 사유, 처리 시각, 감사 로그 `REPORT_DISMISS` |

- **대상**: `COMPANY`는 승인된 업체, `REVIEW`는 공개된 리뷰를 `targetId`로 정한다. `MEMBER`는 회원 ID를 받지 않고 `matchId`로 정한다. 그 매칭에서 선택된 업체만 요청자를 신고할 수 있다.
- **신고자**: 인증 정보에서 정한다. 본인, 본인이 관리하는 업체, 본인이 쓴 리뷰는 신고할 수 없다.
- **중복 접수**: 같은 회원이 같은 대상에 낸 신고가 `RECEIVED`면 `409 REPORT_409`다. 동시에 보내도 DB의 `UK(open_key)`가 하나만 남긴다. 처리된 뒤에는 다시 신고할 수 있다.
- **중복 처리**: 신고 행을 잠그고 판단한다. 같은 결과를 다시 보내면 처음 결과(관리자·사유·시각)를 `200`으로 돌려주고 이력을 늘리지 않는다. 다른 결과면 `409 REPORT_STATE_409`다. 처리한 신고는 다시 열지 않는다.
- **조치는 따로**: 신고 처리는 결과만 기록한다. 리뷰 숨김과 업체 이용 정지(14단계)는 각 API로 먼저 하고 그 내용을 처리 사유에 적는다.

### 리뷰 숨김의 영향

| 화면·기능 | 숨긴 뒤 |
| --- | --- |
| 업체 프로필의 리뷰 목록, 업체의 받은 리뷰 | 나오지 않는다 |
| 평균 평점·리뷰 수(프로필, 받은 견적·비교, 평점순 정렬, 매칭 상세) | **공개 리뷰만** 센다. 남은 리뷰가 없으면 `null`(평점 없음)과 `0` |
| 작성자의 매칭 리뷰 조회 | `hidden: true`, `canEdit: false`와 본문. 다른 참여자에게는 `review: null` |
| 작성자의 수정·삭제·다시 쓰기 | `409`(원본 보존) |
| 업체 답변, 새 신고 | `404 REVIEW_404` |
| 원본·답변·처리 이력 | DB에 그대로 남는다. 감사 로그 `REVIEW_HIDE`에 관리자·사유·시각을 남긴다 |

이미 숨긴 리뷰를 다시 숨기면 처음 사유와 시각을 돌려준다. 숨김을 되돌리는 API는 없다.

### 운영 통계 기준

저장해 둔 집계 없이 원본을 조회할 때마다 센다. 한 매칭이 기간 안에 확정되고 취소됐으면 확정과 취소에 모두 들어간다.

| 지표 | 기준 시각 | 포함 상태 | 같은 수가 나오는 목록 조건 |
| --- | --- | --- | --- |
| `requestsPublished` | 게시 `published_at` | 게시된 요청 전체 | `/quote-requests?from&to` |
| `offersSubmitted` | 첫 제출 `submitted_at` | 만료·철회·마감한 견적 포함. 수정은 세지 않음 | `/quote-offers?from&to` |
| `matchesConfirmed` | 업체 수락 `confirmed_at` | 뒤에 취소·완료된 매칭 포함 | `/matches?basis=CONFIRMED&from&to` |
| `matchesCompleted` | 이사 완료 `completed_at` | `COMPLETED` | `/matches?basis=COMPLETED&from&to` |
| `matchesCancelled` | 종료 `closed_at` | `CANCELLED`. 확정 전 선택 취소 포함, 거절·만료 제외 | `/matches?basis=CANCELLED&from&to` |
| `reportsReceived` | 접수 `created_at` | 신고 전체 | `/reports?basis=RECEIVED&from&to` |
| `reportsHandled` | 처리 `handled_at` | `RESOLVED`·`DISMISSED` | `/reports?basis=HANDLED&from&to` |
| `openReports` | 조회 시각 | 지금 `RECEIVED`(기간과 무관) | `/reports?status=RECEIVED` |

- 업체별 통계는 승인된 업체 전체를 견적 제출이 많은 순으로 준다. 활동이 없으면 `0`이다. 목록에 `companyId`(신고는 `targetType=COMPANY&targetId`)를 더하면 같은 수가 나온다.
- 업체별 신고 수는 **업체를 대상으로 한 신고만** 센다. 회원·리뷰 신고는 전체 수에만 들어가므로 업체별 합과 전체가 다를 수 있다.
- 기간을 비우면 오늘까지 30일이고 366일까지 고를 수 있다.

### 운영 관리 API

| 기능 | 메서드·경로 | 권한 |
| --- | --- | --- |
| 신고 접수 | `POST /api/reports` | 로그인 회원(위 표) |
| 견적 요청 현황 | `GET /api/admin/quote-requests?status=&companyId=&q=&from=&to=&page=&size=` | `ADMIN` |
| 견적 요청 상세 | `GET /api/admin/quote-requests/{requestId}` | `ADMIN` |
| 견적 제출 현황 | `GET /api/admin/quote-offers?state=&companyId=&q=&from=&to=&page=&size=` | `ADMIN` |
| 매칭 현황 | `GET /api/admin/matches?state=&basis=&companyId=&q=&from=&to=&page=&size=` | `ADMIN` |
| 매칭 상세 | `GET /api/admin/matches/{matchId}` | `ADMIN` |
| 신고 목록 | `GET /api/admin/reports?status=&targetType=&targetId=&basis=&from=&to=&page=&size=` | `ADMIN` |
| 신고 상세 | `GET /api/admin/reports/{reportId}` | `ADMIN` |
| 신고 처리 | `POST /api/admin/reports/{reportId}/handle` `{ result, reason }` | `ADMIN` |
| 리뷰 숨김 | `POST /api/admin/reviews/{reviewId}/hide` `{ reason }` | `ADMIN` |
| 전체 운영 통계 | `GET /api/admin/operation-stats?from=&to=` | `ADMIN` |
| 업체별 운영 통계 | `GET /api/admin/operation-stats/companies?from=&to=&q=&page=&size=` | `ADMIN` |

모두 `200`이고 목록은 `{ content, page, size, totalElements, totalPages }`다. 매칭의 `state`는 여러 번 줄 수 있다. 매칭의 `basis`는 `SELECTED`(기본)·`CONFIRMED`·`COMPLETED`·`CANCELLED`, 신고의 `basis`는 `RECEIVED`(기본)·`HANDLED`이며, 그 사건이 일어난 것만 찾고 `from`·`to`도 그 시각에 적용한다. 요청 목록의 `companyId`는 그 업체가 견적을 낸 요청을 찾는다. 처리·숨김 사유는 1~500자다.

```json
// POST /api/reports. COMPANY·REVIEW는 targetId, MEMBER는 matchId. OTHER면 detail 필수(1000자)
{ "targetType": "REVIEW", "targetId": 12, "reason": "ABUSE", "detail": "욕설이 있어요" }
// 응답
{ "id": 5, "targetType": "REVIEW", "reason": "ABUSE", "status": "RECEIVED", "createdAt": "2026-12-20T03:00:00" }

// 견적 요청 현황 content[]. offerCount는 만료·철회를 포함한 받은 견적 수
{ "id": 21, "status": "MATCHED", "fromRegion": "SEOUL", "toRegion": "GYEONGGI", "moveDate": "2027-03-01",
  "preferredTime": "MORNING", "moveType": "HOME", "offerCount": 2, "publishedAt": "2026-12-18T01:00:00",
  "closesAt": "2026-12-21T01:00:00", "cancelledAt": null }

// 견적 제출 현황 content[], 견적 요청 상세의 offers[]
{ "id": 31, "requestId": 21, "companyId": 3, "companyName": "가온이사", "state": "MATCHED", "revision": 1,
  "totalWon": 1000000, "validUntil": "2026-12-28T14:59:59", "submittedAt": "2026-12-19T01:00:00",
  "updatedAt": "2026-12-19T01:00:00", "withdrawnAt": null }

// 견적 요청 상세
{ "id": 21, "status": "MATCHED", "previousRequestId": null, "fromRegion": "SEOUL", "toRegion": "GYEONGGI",
  "originCondition": { "floor": 12, "elevator": true, "parking": "AVAILABLE" },
  "destinationCondition": { "floor": 3, "elevator": false, "parking": "LIMITED" },
  "schedule": { "moveDate": "2027-03-01", "preferredTime": "MORNING" },
  "services": { "moveType": "HOME", "serviceOptions": ["FULL_PACKING"] }, "includeInventory": true, "attachLayout": true,
  "publishedAt": "2026-12-18T01:00:00", "closesAt": "2026-12-21T01:00:00", "cancelledAt": null, "offers": [] }

// 매칭 현황 content[], 매칭 상세의 match
{ "id": 41, "requestId": 21, "offerId": 31, "companyId": 3, "companyName": "가온이사", "state": "CONFIRMED",
  "totalWon": 1000000, "fromRegion": "SEOUL", "toRegion": "GYEONGGI", "moveDate": "2027-03-01", "moveType": "HOME",
  "selectedAt": "2026-12-19T01:00:00", "confirmedAt": "2026-12-19T02:00:00", "startedAt": null, "completedAt": null,
  "closedAt": null, "closeReason": null, "updatedAt": "2026-12-19T02:00:00" }

// 매칭 상세. cancelRequest와 history는 18단계와 같은 형식
{ "match": { "...": "위와 같음" }, "cancelRequest": null, "rejectReason": null,
  "history": [ { "type": "SELECT", "state": "PENDING", "actor": "REQUESTER", "reason": null, "createdAt": "2026-12-19T01:00:00" } ] }

// 신고 목록 content[]. companyName은 신고된 업체나 리뷰를 받은 업체. 회원 신고이거나 리뷰가 지워졌으면 null
{ "id": 5, "targetType": "REVIEW", "targetId": 12, "companyName": "가온이사", "reason": "ABUSE", "status": "RECEIVED",
  "createdAt": "2026-12-20T03:00:00", "handledAt": null }

// 신고 상세·처리 응답. review는 지금 리뷰(지워졌으면 null), history는 감사 로그(최근 순)
{ "id": 5, "targetType": "REVIEW", "targetId": 12, "reporter": { "id": 8, "displayName": "민지" },
  "targetUser": { "id": 7, "displayName": "하늘" }, "company": { "id": 3, "name": "가온이사" },
  "review": { "id": 12, "companyId": 3, "authorId": 7, "rating": 1, "content": "…", "createdAt": "2026-12-20T02:00:00",
    "hiddenAt": null, "hiddenReason": null },
  "reportedContent": "…", "matchId": null, "reason": "ABUSE", "detail": "욕설이 있어요", "status": "RECEIVED",
  "handledBy": null, "handleReason": null, "handledAt": null, "createdAt": "2026-12-20T03:00:00", "history": [] }

// 리뷰 숨김 응답은 위 review와 같은 형식

// 전체 운영 통계
{ "from": "2026-11-21", "to": "2026-12-20",
  "counts": { "requestsPublished": 12, "offersSubmitted": 30, "matchesConfirmed": 8, "matchesCompleted": 5,
    "matchesCancelled": 1, "reportsReceived": 3, "reportsHandled": 2 }, "openReports": 1 }

// 업체별 운영 통계 content[]
{ "companyId": 3, "companyName": "가온이사", "offersSubmitted": 12, "matchesConfirmed": 4, "matchesCompleted": 3,
  "matchesCancelled": 0, "reportsReceived": 1, "reportsHandled": 1 }
```

`reason`(신고 사유): `FRAUD`(사기·금전 요구), `FALSE_INFORMATION`(사실과 다른 정보), `NO_SHOW`(약속 불이행·연락 두절), `ABUSE`(욕설·괴롭힘), `PRIVACY`(개인정보 노출), `SPAM`(광고·도배), `OTHER`(기타).

### 운영 관리 오류

| HTTP | 코드 | 조건 |
| --- | --- | --- |
| `400` | `COMMON_400` | 대상·사유 누락, 본인 신고, 시작이 끝보다 늦거나 366일을 넘는 기간, `status=DRAFT`, 알 수 없는 상태 |
| `401` | `COMMON_401` | 로그인하지 않음 |
| `403` | `AUTH_ADMIN_403` | `ADMIN`이 아닌 회원의 관리자 API |
| `403` | `AUTH_PARTNER_403` / `PARTNER_SUSPENDED` | 업체가 아니거나 이용 정지된 업체의 회원 신고 |
| `404` | `QUOTE_404` / `MATCH_404` / `REPORT_404` / `REVIEW_404` / `PARTNER_COMPANY_404` | 대상이 없음. 다른 업체의 매칭으로 회원 신고, 숨긴 리뷰 신고 포함 |
| `409` | `REPORT_409` | 처리 전인 같은 신고가 있음 |
| `409` | `REPORT_STATE_409` | 이미 다른 결과로 처리된 신고 |
| `409` | `REVIEW_HIDDEN_409` | 작성자가 숨겨진 리뷰를 수정·삭제 |

## 회원·카카오 JWT 인증 계약

### 적용 결정

- 제공자는 카카오 하나이며 카카오 회원번호(`id`)를 `oauth_identity(provider, subject)`로 저장한다.
- 카카오 동의항목은 `profile_nickname`, `account_email`만 요청한다. 닉네임과 이메일은 최초 입력 기본값이며, 이메일로 회원을 식별·병합하지 않는다.
- 신규 계정은 `signup_completed=false`로 생성한다. 표시 이름 확인을 마쳐야 일반 서비스 API를 사용할 수 있다. 기존 회원도 미완료 상태면 동일하게 입력 화면으로 보낸다. 전화번호·생일·성별 등은 수집하지 않는다.
- OAuth2 인가 요청 동안만 서버 세션을 사용하고 로그인 성공 직후 폐기한다. 성공 응답은 토큰을 URL에 넣지 않는다.
- Access Token은 Bearer JWT이며 정확히 180초 동안 유효하다. FE 메모리에만 저장하고 서명·만료·`token_type=access`를 검증한다.
- Refresh Token은 `HttpOnly`, `SameSite=Lax`, `/api/auth` 경로 쿠키다. 유효 시간은 `JWT_REFRESH_TOKEN_TTL` 설정(기본 14일)이며 갱신할 때마다 이전 토큰을 폐기한다.
- 보호 API에 비로그인·만료·유효하지 않은 Access Token을 보내면 `401 COMMON_401`을 반환한다.
- 상태 변경 요청은 `XSRF-TOKEN` 쿠키와 `X-XSRF-TOKEN` 헤더를 사용한다. 개발 FE Origin은 `http://localhost:5173`이며 자격 증명 요청을 허용한다.

### API 목록

| 기능 | 메서드·경로 | 인증 | 성공 |
| --- | --- | --- | --- |
| 카카오 로그인 시작 | `GET /oauth2/authorization/kakao` | 공개 | 카카오 인가 화면으로 `302` |
| 카카오 서버 콜백 | `GET /login/oauth2/code/kakao` | 공개, 카카오 호출 | 성공 시 FE `/auth/callback?status=success`, 실패·취소 시 FE `/login?error=oauth_failed`로 `302` |
| CSRF 토큰 | `GET /api/auth/csrf` | 공개 | `200`, 토큰 응답과 `XSRF-TOKEN` 쿠키 |
| 로그인 토큰 교환 | `POST /api/auth/exchange` | OAuth 성공 전달 쿠키, CSRF | `200`, Access Token; 전달 쿠키 삭제 |
| 토큰 갱신 | `POST /api/auth/refresh` | Refresh 쿠키, CSRF | `200`, Access Token과 회전된 Refresh 쿠키 |
| 로그아웃 | `POST /api/auth/logout` | Refresh 쿠키, CSRF | `200`, Refresh 폐기와 인증 쿠키 삭제 |
| 내 정보 조회 | `GET /api/users/me` | Bearer Access Token | `200`, 현재 사용자 |
| 내 정보 수정 | `PUT /api/users/me` | Bearer Access Token, CSRF | `200`, 수정된 현재 사용자 |
| 가입 완료 | `POST /api/users/me/signup` | Bearer Access Token, CSRF, 미완료 회원 | `200`, 완료된 현재 사용자 |

교환·갱신 성공 응답의 `data`는 다음 형식이며 Refresh Token은 응답 본문에 포함하지 않는다.

```json
{ "accessToken": "<redacted>", "tokenType": "Bearer", "expiresIn": 180 }
```

`expiresIn`은 초 단위다. 새로 발급한 Access Token은 180이며, OAuth 교환이 늦어진 경우에는 JWT의
실제 만료 시각까지 남은 초를 반환하므로 180보다 작을 수 있다. Refresh Token 회전은 같은 로그인
세션 계보를 유지하며, 로그아웃은 해당 계보 전체를 폐기한다. 다른 기기의 로그인 계보는 폐기하지 않는다.
회전 트랜잭션이 커밋된 뒤 응답이 유실되면 이전 Refresh Token은 재사용하지 않고 다시 로그인하는
fail-closed 정책을 사용한다.

카카오 앱에는 `KAKAO_REDIRECT_URI`와 완전히 같은 Redirect URI를 등록한다. 기본 로컬 값은
`http://localhost:8080/login/oauth2/code/kakao`다. `KAKAO_LOGIN_KEY`에는 REST API 키를 설정하고,
REST API 키의 Client Secret이 활성화된 앱은 `KAKAO_CLIENT_SECRET`을 설정한다.

### 내 정보 응답

```json
{
  "success": true,
  "data": {
    "id": 1,
    "displayName": "카카오 닉네임",
    "email": "user@example.com",
    "signupCompleted": false,
    "role": "USER",
    "provider": "KAKAO",
    "createdAt": "2026-12-10T09:30:00",
    "mibtOnboardingStatus": "PENDING",
    "latestMibtResult": null
  }
}
```

`role`은 서비스 계정 역할(`USER`·`PARTNER`·`ADMIN`)이다. 화면 안내용이며 서버는 요청마다 DB 값으로 권한을 다시 확인한다([13단계 계약](#13단계-이사업체-회원권한-계약-확장)).


`PUT /api/users/me` 요청은 다음과 같다. 변경 가능한 필드는 표시 이름 하나이며 공백이 아니고 60자 이하여야 한다.

```json
{
  "displayName": "새 표시 이름"
}
```

`POST /api/users/me/signup`은 `{ "displayName": "표시 이름" }`을 받는다. 앞뒤 공백을 제거한 1~60자만 허용한다. 이미 완료한 계정의 재요청은 `409 USER_409`이며, 누락·공백·초과는 `400 COMMON_400`이다. 내 정보 조회와 가입 완료, 로그아웃을 제외한 `/api/**`는 미완료 회원에게 `403 USER_403`을 반환한다. 가입 완료 후 FE는 원래 목적지 또는 `/mypage`로 이동한다.

### 인증 오류

```json
{
  "success": false,
  "error": {
    "code": "COMMON_401",
    "message": "로그인이 필요합니다."
  }
}
```

인증은 되었지만 권한이 없으면 HTTP `403`과 `COMMON_403`을 사용한다. 입력 검증 실패는 HTTP `400`과
`COMMON_400`을 사용한다. 로그인 실패·취소의 외부 오류 상세는 URL에 노출하지 않고 고정 코드
`oauth_failed`만 FE에 전달한다.
Access Token이 만료된 상태에서 정보 수정처럼 CSRF 검사가 필요한 보호 API를 호출해도 `401 COMMON_401`을
반환한다. 인증된 사용자가 CSRF 토큰 없이 변경을 요청하면 `403 COMMON_403`을 반환한다.

## 7단계 MIBT 인테리어 선호도 검사 계약

### 적용 결정

- 인증과 가입을 완료한 본인만 문항·결과에 접근한다. 상태 변경 API는 CSRF 토큰이 필요하다.
- 간단 검사는 `QUICK`/`quick-v1` 10문항, 정밀 검사는 `DETAILED`/`detailed-v2` 30문항이다.
- 채점표는 서버 자원이며 문항 조회 응답에 포함하지 않는다. 유형과 점수는 서버가 계산한다.
- 결과 저장, 회원 최근 결과 연결, 온보딩 완료 전환은 한 트랜잭션이다.

### API 목록

| 기능 | 메서드·경로 | 인증 | 성공 |
| --- | --- | --- | --- |
| 활성 문항 조회 | `GET /api/mibt/questions?mode=QUICK` | 가입 완료 세션 | `200`, 버전과 문항 세트 |
| 응답 제출 | `POST /api/mibt/results` | 가입 완료 세션, CSRF | `200`, 저장된 결과와 추천 |
| 결과 이력 | `GET /api/mibt/results` | 가입 완료 세션 | `200`, 최신순 본인 이력 |
| 최근 결과 | `GET /api/mibt/results/latest` | 가입 완료 세션 | `200`, 최근 결과 |
| 결과 상세 | `GET /api/mibt/results/{resultId}` | 가입 완료 세션, 본인 | `200`, 결과 상세 |
| 온보딩 건너뛰기 | `POST /api/mibt/onboarding/skip` | 가입 완료 세션, CSRF | `200`, 결과 생성 없음 |

### 문항 조회 응답

```json
{
  "success": true,
  "data": {
    "mode": "DETAILED",
    "version": "detailed-v2",
    "testVersion": 2,
    "totalCount": 30,
    "questions": [{
      "id": "D01",
      "text": "살고 싶은 거실은?",
      "displayMode": "IMAGE",
      "displayOrder": 1,
      "options": [{
        "id": "D01_A",
        "label": "화이트와 여백이 있는 미니멀 거실",
        "displayOrder": 1,
        "imageUrl": "/mibt/images/v2/D01_A.webp",
        "imageAlt": "화이트와 여백이 있는 미니멀 거실"
      }]
    }]
  }
}
```

### 제출 요청과 결과 응답

```json
{
  "mode": "QUICK",
  "questionVersion": "quick-v1",
  "answers": [
    { "questionId": "Q01", "optionId": "Q01_D" },
    { "questionId": "Q02", "optionId": "Q02_D" }
  ]
}
```

실제 제출은 활성 세트의 모든 문항을 정확히 한 번 포함해야 한다. 응답의 `data`는 다음 형식이며 이력·최근·상세 API도 같은 결과 형식을 쓴다.

```json
{
  "success": true,
  "data": {
    "id": 41,
    "mode": "QUICK",
    "resultType": "M01",
    "tiedTypes": ["M01"],
    "nearbyTypes": ["M08"],
    "questionVersion": "quick-v1",
    "scoringVersion": "score-v1",
    "completedAt": "2026-12-11T02:30:00",
    "recommendation": {
      "name": "여백 수집가",
      "description": "정돈된 동선과 비워 둔 공간에서 편안함을 느끼는 유형",
      "style": "미니멀",
      "keywords": ["숨은 수납", "직선 가구", "여백"],
      "colors": ["#F5F3EF", "#E0DDD6", "#A6A7A4", "#343434"],
      "imageUrl": "/mibt/images/M01.webp"
    }
  }
}
```

### MIBT 오류

| HTTP | 코드 | 조건 |
| --- | --- | --- |
| `400` | `COMMON_400` | JSON 변환 실패, 알 수 없는 `mode`, 빈 `answers`, `answers` 내부 `null`, DTO 필드 형식 오류 |
| `400` | `MIBT_400` | 문항 누락·중복, 잘못된 선택지, 모드·버전 불일치 |
| `401` | `COMMON_401` | 비로그인·만료 세션 |
| `403` | `USER_403` | 가입 미완료 회원 |
| `403` | `MIBT_403` | 다른 사용자의 결과 상세 접근 |
| `404` | `MIBT_404` | 결과가 없거나 존재하지 않는 ID |

온보딩 건너뛰기는 `mibtOnboardingStatus=SKIPPED`만 저장하고 결과를 만들지 않는다. 완료 또는 건너뛴 사용자는 재로그인 시 강제 온보딩 대상이 아니다. 홈에서는 상태와 관계없이 재검사할 수 있다.

## 남이사 AI 챗봇

모든 경로의 `{projectId}`는 워크스페이스 ID와 같다. 가입 완료 인증 사용자만 호출하며 대화는 프로젝트 멤버십과
대화 소유권을 모두 확인한다. 상태 변경 요청은 기존 CSRF/JWT 정책을 따른다.

| 기능 | 메서드·경로 | 응답 |
| --- | --- | --- |
| 대화 생성 | `POST /api/projects/{projectId}/ai/conversations` | `201`, 대화 |
| 내 대화 목록 | `GET /api/projects/{projectId}/ai/conversations?page=0&size=20` | `200`, 최신순 페이지 |
| 이전 메시지 | `GET /api/projects/{projectId}/ai/conversations/{conversationId}/messages?page=0&size=50` | `200`, 오래된 순 페이지 |
| 질문·스트림 | `POST /api/projects/{projectId}/ai/conversations/{conversationId}/messages:stream` | `text/event-stream` |
| 일반 상담 스트림 | `POST /api/ai/general/messages:stream` | `text/event-stream` |

일반 상담(#150)은 프로젝트 없이 묻는 챗봇 `일반` 탭이다. 대화를 서버에 저장하지 않으므로 화면이 최근 대화를
함께 보낸다. 본문은 `{ "content": "현관에 거울을 둬도 될까요?", "history": [{ "role": "USER", "content": "…" },
{ "role": "ASSISTANT", "content": "…" }] }`이다. `content` 규칙은 프로젝트 질문과 같고, `history`는 최대 40개까지
받되 서버는 최근 10개만 쓰며 각 4,000자 넘는 부분은 자른다. 역할이 없거나 내용이 빈 항목은 버린다.
모델에는 지식 문서 검색(`search_knowledge`)만 주고 공간·가구·MIBT·배치 제안 Tool은 주지 않는다. 모델이 다른
Tool을 불러도 실행하지 않는다. 이벤트는 `message`(`{"delta"}`), `sources`, `done`(`{"inputTokens","outputTokens"}`),
`error`이며 `suggestion`은 오지 않는다. 사용자별 요청 한도와 AI 비활성(`AI_NOT_READY`) 규칙은 같다.

질문 본문은 `{ "requestId": "UUID", "content": "소파가 이 방에 맞을까?" }`이다. `content`는 양끝 공백을
제거한 뒤 내부 공백을 포함해 1~2,000자이며, `requestId`는 재시도에도 동일하게 보내는 클라이언트 생성 UUID다.
대화 생성 요청 본문은 없다.
목록의 `size`는 1~50, 메시지는 1~100이다. 페이지 응답은 `content`, `page`, `size`, `totalElements`,
`totalPages`를 포함한다.

SSE는 인증 헤더를 보낼 수 있는 `fetch` 스트림으로 연결하고 토큰을 URL에 넣지 않는다.

```text
event: message
data: {"conversationId":12,"messageId":null,"delta":"소파의 폭은"}

event: done
data: {"conversationId":12,"messageId":81,"requestId":"UUID","inputTokens":234,"outputTokens":96}

event: error
data: {"code":"AI_TIMEOUT","message":"답변 시간이 초과됐어요. 다시 시도해 주세요."}

event: suggestion
data: {"pageId":"page-1","summary":"소파를 북쪽 벽에 붙여 문 앞을 비워요","topic":"배치","moves":[{"furnitureId":"sofa","x":2000,"z":600,"rotation":180,"reason":"문이 열리는 자리를 비워요"}]}

event: sources
data: {"items":[{"docId":"08_modern_home_fengshui","title":"현대 아파트에 풍수를 적용하는 방법","section":"침실과 침대","url":"https://..."}]}
```

`suggestion`은 모델이 `propose_layout` Tool을 부르고 서버 검사를 통과했을 때 `done`보다 먼저 0회 이상 온다(#107).
화면은 답변 아래에 "편집 화면에서 미리보기" 버튼을 붙인다. 대화 기록에는 저장하지 않아 목록을 다시 불러오면 버튼이 없다.

`sources`는 모델이 `search_knowledge` Tool을 불러 관련 문서를 찾았을 때 `done`보다 먼저 0회 이상 온다(#150). 본문은
모델에만 주고 화면에는 문서 id·제목·섹션·출처 URL만 보낸다. 화면은 같은 문서의 섹션을 묶어 답변 아래 "근거 문서"로
보여 주고, `https://` 링크만 연다. `suggestion`과 같이 대화 기록에는 저장하지 않는다.

연결이 쓰기 가능한 동안 `message`는 0회 이상, `done` 또는 `error`는 최대 한 번 전송한다. 전체 Agent 제한 시간이
지나면 `AI_TIMEOUT`을 전송하고 작업을 취소한다. 클라이언트가 먼저 연결을 끊으면 terminal 이벤트를 받을 수 없으므로
메시지 목록을 다시 조회한다. 답변은 DB 저장 뒤 `done`을 보내므로 `done` 유실 시에도 목록에서 완료 결과를 복구한다.
실패한 사용자 질문은 `FAILED`로 보존하고 부분 AI 답변은 저장하지 않는다. 같은 `requestId`의 완료 요청은 모델을
다시 호출하거나 메시지를 중복 저장하지 않고 기존 `done` 결과를 반환한다. 서버 비정상 종료 등으로 `PROCESSING`
상태가 2분을 넘긴 요청은 다음 요청에서 `FAILED`로 회수되어 같은 `requestId`로 재시도할 수 있다.

| HTTP/이벤트 코드 | 조건 |
| --- | --- |
| `AI_400` | 빈 질문, 길이 초과, 등록되지 않은 Tool/잘못된 인자 |
| `AI_403` | 타인·다른 워크스페이스·존재하지 않는 대화(존재 여부 비공개) |
| `AI_409` | 같은 대화의 다른 질문이 처리 중 |
| `AI_429` | 사용자별 분당 요청 한도 초과 |
| `AI_TIMEOUT` | 모델 전체 제한 시간 초과 |
| `AI_PROVIDER_ERROR` | 모델 호출 실패 |
| `AI_503` | API Key 등 AI 필수 설정 누락. 질문은 저장하지 않음 |

읽기 전용 Tool은 `get_project`, `get_space_dimensions`, `get_furniture_layout`, `get_my_mibt`, `search_knowledge` 다섯 개이고, 배치를 바꾸지 않고
미리보기만 보내는 `propose_layout`이 있다. 사용자·프로젝트 인자는 모델에 받지 않고 인증 사용자와 URL의 프로젝트 범위를 서버가 주입한다.
조회 Tool은 사용자 범위 인자를 받지 않고, 인자 스키마를 선언한 Tool(`propose_layout`, `search_knowledge`)만 그 스키마의 인자를 받는다.
한 답변의 Tool 호출 한도는 기본 6회(`AI_MAX_TOOL_CALLS`)다. 풍수 추천은 배치·공간·문서 검색·추천 전달로 4회를 쓰므로 4회에서 올렸다(#150).

`search_knowledge`(#150)는 `{"query": "1~200자"}`를 받아 풍수·사주·실내 식물·공기 지식 문서(`docs/rag/knowledge`)에서 관련
섹션을 최대 4개 돌려준다. 결과는 `found`, `results[]`(`source` 문서 id, `title`, `section`, `text`)이고, 찾지 못하면 `found:false`와
"지어내지 말 것" 안내를, 검색이 실패하면 예외 대신 `found:false`와 "일반적인 내용이라고 밝힐 것" 안내를 돌려줘 답변이 끊기지 않는다.
검색 방식과 성능은 [측정 기록](measurements/150-fengshui-rag.md)을 따른다.
Tool 결과의 `clientEvent`(`name`, `data`)는 모델에 돌려보내지 않고 같은 이름의 SSE 이벤트로 화면에 보낸다. 한 질문에서
커스텀 Tool은 설정된 횟수까지만 실행한다. 프로젝트·공간·가구 정보가 없으면 `notAvailable`로 반환하고 수치를
추정하지 않는다. MIBT는 프로젝트에 명시적으로 적용한 결과를 우선하며, 없으면 로그인한 본인의 최신 완료 결과를 반환한다. 공동 대표·보조 유형·일치도·스타일·색상·소재·키워드를 함께 제공한다.

워크스페이스 도메인(`WorkspaceAiQueryService`)은 AI에 넘길 공간·배치 정보를 다음 읽기 전용 조회로 제공하고,
`get_space_dimensions`는 `findSpaces`, `get_furniture_layout`은 `findLayout`을 그대로 돌려준다(#63 합의, #107).
좌표는 x가 오른쪽, z가 아래쪽으로 커지고, 방 x·z는 안쪽 왼쪽 위 모서리, 가구 x·z는 중심점, 회전은 위에서 본 시계 방향이다.
이 기준은 Tool 설명마다 넣지 않고 시스템 프롬프트에 한 번 넣는다(Tool 정의는 요청마다 다시 보내므로).

| 조회 | 페이지별 내용 |
| --- | --- |
| `findSpaces` | 페이지 `north`(도면 위쪽에서 시계 방향으로 잰 실제 북쪽 각도, 사용자가 정했을 때만) 또는 `northUnknown: true`(#150). 방 `id`, `name`, `x`, `z`, `width`, `depth`, `height`, `openings[]`(`type` door·window, `wall`, `offset`, `width`, 문이면 `hinge` start·end, `swing` in·out, `doorType` swing·double·sliding·folding·open을 채워 준다(#190)). 벽 없이 이어진 옆방이 있으면 `openTo`(방 ID 목록, #190). `offset`은 북·남쪽 벽이면 방 왼쪽 끝, 동·서쪽 벽이면 방 위쪽 끝에서 잰 mm |
| `findLayout` | 가구 `id`, `number`, `kind`, `name`, `status`, `width`, `depth`, `height`, `x`, `z`, `rotation`, `room`(중심점이 있는 방 이름, 없으면 `null`), `issues[]`(`type` collision·door, `message`) |

`issues`는 편집 화면과 같은 규칙(`findPlacementIssues`, 서버는 `PlacementRules`)으로 계산하며 간섭이 없는 가구에는
넣지 않는다. 모델 입력이 가구 수의 제곱으로 늘지 않도록 문장은 가구마다 3개, 응답 전체 100개까지만 넣는다. 다 넣지 못한
가구에는 `issueCount`(그 가구의 전체 간섭 수)를, 응답 최상위에는 `omittedIssues`(빠진 문장 수)를 넣는다. 편집 화면처럼 방이 없는 페이지는 간섭을 계산하지 않는다. 두 구현은 `backend/src/test/resources/placement-issues.json`으로 같이 검사한다.

#### AI 배치 추천 형식(#61, 전달 #107)

편집 화면은 AI 배치 추천을 아래 형식으로 받아 미리보기·간섭 검사·적용을 한다(`showSuggestion`). 챗봇은 `propose_layout`
Tool 인자로 이 형식을 만들고, 서버가 검사한 뒤 SSE `suggestion` 이벤트로 보낸다. 좌표와 회전은 `findLayout`과 같다.
서버는 화면보다 엄격하게 본다: 옮기는 가구는 최대 10개(출력 토큰 한도), `summary`는 비울 수 없고, 페이지에 없는 가구 ID는
거절해 모델이 고쳐 다시 부르게 한다. 거절 이유는 모델에만 돌려주고 화면에는 이벤트를 보내지 않는다.

```json
{
  "pageId": "page-1",
  "summary": "소파를 북쪽 벽에 붙여 문 앞을 비워요",
  "topic": "배치",
  "moves": [
    { "furnitureId": "sofa", "x": 2000, "z": 600, "rotation": 180, "reason": "문이 열리는 자리를 비워요" }
  ]
}
```

| 필드 | 규칙 |
| --- | --- |
| `pageId` | 추천한 페이지. 없으면 열지 않는다 |
| `summary` | 한 줄 요약, 200자 이하. 없으면 빈 글 |
| `topic` | 선택. 추천의 주된 근거, 10자 이하. 서버는 `배치`·`풍수`·`동선`·`채광`·`수납` 중 하나만 보내고 다른 값은 `배치`로 바꾼다(#150) |
| `adds` | 선택. "남이사 대신 도와주기"로 새로 놓는 가구 목록(서버 최대 8개, 화면 최대 20개). 각 항목은 `kind`(저장 형식의 가구 종류 24개 중 하나, `FurnitureKinds.ALL`), `name`(30자 이하), `width`·`depth`·`height`(1~10,000mm, 회전 0 기준), `x`·`z`(가구 중심 mm), `rotation`(0·90·180·270), `reason`(100자 이하)이다. 없으면 서버가 필드를 빼고, `moves`와 `adds`가 모두 비면 거절한다. 화면은 새 가구를 `구매 예정(PLANNED)`으로 기존 번호 뒤에 놓는다(#150) |
| `mibt` | 선택. 추천에 반영한 MIBT 취향 `{name, source}`. 모델이 `propose_layout`의 `mibtApplied: true`로 반영했다고 알리고, 사용자에게 MIBT 결과(프로젝트 적용 결과 → 본인 최신 결과 순)가 있을 때만 서버가 이름을 찾아 붙인다. 모델이 이름을 직접 쓰지 않는다. 화면은 `name`(60자 이하)만 읽고, 형식이 틀리면 추천은 보여 주고 취향만 뺀다(#150) |
| `moves[]` | 1~200개. 같은 가구를 두 번 넣을 수 없다 |
| `moves[].furnitureId` | 기존 가구 ID. 지금 페이지에 없는 가구는 빼고 보여 주며 개수를 알린다 |
| `moves[].x`, `z` | 가구 중심(mm), 절댓값 100,000 이하. mm 정수로 반올림한다 |
| `moves[].rotation` | 0·90·180·270 |
| `moves[].reason` | 선택. 옮기는 이유 한 문장 |

하나라도 규칙에 맞지 않으면 일부만 보여 주지 않고 열지 않는다. 미리보는 동안 배치는 바뀌지 않고, 적용하면 추천대로 옮긴
결과를 편집 하나로 저장해 실행 취소 한 번으로 되돌린다. 예시와 기댓값은 `backend/src/test/resources/placement-suggestion.json`에 있다.

**챗봇 안에서 허용(#150)**: 답변의 `AI 배치 추천` 카드에 `미리보기`와 `새 페이지로 만들기`가 있다. `새 페이지로 만들기`를 누르면 아래 "새 추천안으로 저장"과 같은 규칙으로 바로 페이지를 만들고 카드에 "새 페이지로 만들었어요"를 표시한다. 보기 권한이거나 다른 프로젝트의 워크스페이스에서는 만들지 않고 이유를 카드에 보여 준다.

**AI 배치 버튼(#150)**: 챗봇 첫 화면의 `가구 배치 추천`은 기존 가구만 옮기도록(`adds` 빈 배열), `남이사 대신 도와주기`는 방 크기·문·창문(`hinge`·`swing`)을 보고 새 가구까지 놓도록 질문을 보낸다. 공간 조회(`get_space_dimensions`)는 문의 `hinge`·`swing`이 없으면 화면과 같은 기본값 `start`·`in`을 채워 AI가 되묻지 않게 한다. 새 가구 인자 때문에 답변 출력 토큰 기본값을 1,200에서 2,000으로 올렸다(`AI_MAX_OUTPUT_TOKENS`).

**새 추천안으로 저장(#150)**: 미리보기에서 원본 페이지를 바꾸지 않고 추천 배치를 새 페이지로 만든다. 방·벽지·북쪽은 원본을 잇고
가구는 추천 위치로 둔다. 이름은 `AI 추천 · {topic}`(주제가 없으면 `배치`)이고 같은 이름이 있으면 ` 2`, ` 3`을 붙인다. 추천 요약과
`MIBT 취향 반영: {이름}`, 실제로 옮긴 가구의 이유는 페이지 `note`(1,500자 이하)로 저장한다. 원본 바로 뒤에 넣고 새 페이지를 열며, 실행 취소 한 번으로
추천안이 사라진다. 페이지가 이미 50개(`WorkspaceDocument.MAX_PAGES`)면 만들지 않고 "50개까지" 안내를 보여 준다.
페이지 `note`는 공개 공유 응답과 업체 견적용 배치도에 넣지 않는다(두 응답 모두 필드를 골라 담는다).

# 시연 아이디·비밀번호 인증 (팀 요청 추가 결정)

Notion 원문의 카카오 로그인에 더해 로컬·시연 환경 전용 인증을 추가한다. 기존 OAuth·토큰 갱신 계약은 유지한다.
`naisa.demo.enabled=true`와 `local` 또는 `demo` 프로필을 함께 사용해야 다음 두 경로가 등록된다.
그 외 환경에서는 두 경로 모두 404다. #169부터 프론트 로그인 폼은 항상 보이고 `POST /api/auth/login`을 쓴다.

| 메서드·경로 | 인증 | 응답 |
| --- | --- | --- |
| `GET /api/auth/demo` | 공개 | `200`, `data: true` (캐시 금지) |
| `POST /api/auth/demo` | 공개, 기존 CSRF 필수 | `200`, 기존 토큰 응답과 HttpOnly Refresh 쿠키 |

POST 본문은 `{ "loginId": "demo-user", "password": "<local credential>" }`이다.
아이디는 공백 불가·최대 60자, 비밀번호는 공백 불가·최대 72자다. 역할 인자는 받지 않는다.
자격증명 불일치·미등록 아이디는 동일한 `401 COMMON_401`, 입력 오류는 `400 COMMON_400`,
비로그인 요청의 CSRF 누락은 기존 정책에 따라 `401 COMMON_401`이다. 토큰은 기존 `TokenService`로 발급하고 기존 갱신·로그아웃을 사용한다.
로그인 성공 후 현재 사용자 응답은 `provider: "DEMO"`이며 역할은 요청마다 기존 DB 권한 검사로 확인한다.
관리자를 포함한 초기 계정은 이 환경에서만 생성하며 DB에는 BCrypt 해시만 저장한다.
초기화는 계정별 고유 비밀번호를 로컬 파일에 보존하고 기존 계정의 비밀번호를 바꾸지 않는다.

# 아이디·비밀번호 회원가입·로그인 (#169, 팀 요청 추가 결정)

카카오 로그인과 별개로 모든 환경에서 아이디·비밀번호로 가입하고 로그인한다. 토큰 발급·갱신·로그아웃은 기존 계약을 그대로 쓴다.

| 메서드·경로 | 인증 | 성공 응답 |
| --- | --- | --- |
| `POST /api/auth/signup` | 공개, 기존 CSRF 필수 | `201`, 기존 토큰 응답과 HttpOnly Refresh 쿠키(캐시 금지) |
| `POST /api/auth/login` | 공개, 기존 CSRF 필수 | `200`, 기존 토큰 응답과 HttpOnly Refresh 쿠키(캐시 금지) |

두 요청의 본문은 `{ "loginId": "naisa01", "password": "<password>" }`이다.

- 아이디: 영문 소문자로 시작하는 4~20자의 영문 소문자·숫자(`^[a-z][a-z0-9]{3,19}$`).
- 비밀번호: 8~64자, 영문 3자 이상, 숫자 포함, 특수문자(영문·숫자가 아닌 ASCII 기호) 포함, 공백 없음. 첫 글자 대문자 조건은 두지 않는다.
- 가입하면 표시 이름은 아이디로 정하고 가입 완료 상태가 된다. MIBT 온보딩은 `PENDING`으로 남는다. 비밀번호는 기존 `password_hash`에 BCrypt 해시로만 저장한다.
- 로그인한 현재 사용자 응답의 `provider`는 `"LOCAL"`이다.
- 시연 환경이 켜져 있으면 `POST /api/auth/login`에 시연 아이디를 보내도 시연 로그인과 같이 처리한다.

| 상태 | 코드 | 조건 |
| --- | --- | --- |
| `400` | `COMMON_400` | 아이디·비밀번호 형식 위반, 본문 누락 |
| `401` | `COMMON_401` | 아이디 없음·비밀번호 불일치(같은 응답), 비로그인 요청의 CSRF 누락 |
| `409` | `USER_LOGIN_ID_409` | 이미 사용 중인 아이디(가입·시연 아이디 포함) |

# 방문자 통계 (#177)

화면에는 보이지 않는 운영 통계다. 보는 방법은 [서비스 지표](18_SERVICE_METRICS.md)에 있다.

| 메서드·경로 | 인증 | 성공 응답 |
| --- | --- | --- |
| `POST /api/visits` | 공개, 기존 CSRF 필수 | `204`, 본문 없음 |
| `GET /api/admin/visit-stats?from=&to=` | ADMIN | `200`, 날짜별 집계와 오늘 현재 값 |

- `POST /api/visits` 본문은 `{ "visitorId": "<브라우저 UUID>" }`이다. 화면이 로그인 확인 뒤 한국 날짜 기준 하루 한 번(익명·회원 각각) 보낸다. 로그인했으면 회원 번호로, 아니면 `visitorId`로 세고 SHA-256 해시만 저장한다. 같은 날 같은 방문자는 한 번만 센다. UUID 형식이 아니면 `400 COMMON_400`.
- `GET /api/admin/visit-stats`의 `from`·`to`는 한국 날짜(양 끝 포함), 비우면 오늘까지 30일, 최대 366일이다. 응답 `data.days[]`는 `statDate`, `visitorCount`(그날 방문자), `memberVisitorCount`(그중 회원), `newVisitorCount`(처음 온 방문자), `cumulativeVisitorCount`(누적 방문자), `signupCount`(그날 가입), `cumulativeUserCount`(누적 회원)이다. `data.today`는 아직 집계 전인 오늘의 `date`, `visitorCount`, `memberVisitorCount`, `newVisitorCount`, `cumulativeVisitorCount`, `signupCount`, `cumulativeUserCount`다(#185에서 신규 방문자·가입·누적 회원을 더했다). 관리자 화면 `/admin/visits`가 이 응답을 보여 준다.


# 문의·피드백 계약 (#181)

메인 `자주 묻는 질문` 옆 `문의하기`와 `/inquiry` 화면이 쓴다. 들어온 문의는 관리자 `문의 관리`에서 본다.

| 메서드·경로 | 인증 | 성공 응답 |
| --- | --- | --- |
| `POST /api/inquiries` | 공개, 기존 CSRF 필수 | `201`, `data.id`·`data.createdAt`(UTC) |
| `GET /api/admin/inquiries?status=&page=&size=` | ADMIN | `200`, 최근 접수 순 `AdminPage` |
| `GET /api/admin/inquiries/{inquiryId}` | ADMIN | `200`, 문의 한 건 |
| `POST /api/admin/inquiries/{inquiryId}/status` | ADMIN, CSRF | `200`, 바뀐 문의 한 건 |

- 접수 본문은 `{ "category": "QUESTION|BUG|SUGGESTION|OTHER", "title": "1~100자", "content": "1~2000자", "email": "선택, 254자" }`다. 앞뒤 공백은 지우고 저장하며, 빈 이메일은 저장하지 않는다. 로그인했으면 회원 번호를 함께 남긴다.
- 같은 사람(회원이면 회원 번호, 아니면 요청 IP)은 1시간에 5건까지 받는다. 넘으면 `429 INQUIRY_429`. 회원 번호와 IP는 SHA-256 해시(`client_hash`)만 저장하고 응답에 내보내지 않는다. 운영에서는 Caddy가 넘긴 `X-Forwarded-For`(`SERVER_FORWARD_HEADERS_STRATEGY=native`)로 실제 IP를 쓴다.
- 관리자 응답 항목은 `id`, `userId`(비회원 `null`), `userName`(지금 표시 이름), `category`, `title`, `content`, `email`, `status`(`RECEIVED`·`RESOLVED`), `adminMemo`, `handledAt`, `createdAt`이다. `status`는 `RECEIVED`·`RESOLVED` 중 하나로 거르며, 비우면 전체다. `size`는 1~100, 기본 20.
- 상태 변경 본문은 `{ "status": "RESOLVED|RECEIVED", "memo": "선택, 500자" }`다. `RESOLVED`면 처리한 관리자와 시각을 남기고, `RECEIVED`로 돌리면 둘 다 비운다. 메모는 보낸 값으로 바꾼다.

| HTTP | 코드 | 조건 |
| --- | --- | --- |
| `400` | `COMMON_400` | 종류 누락·잘못된 종류, 제목·내용 공백이나 길이 초과, 이메일 형식 오류 |
| `401`·`403` | `COMMON_401`·`COMMON_403` | CSRF 누락(접수), 관리자 API의 비로그인·ADMIN 아님 |
| `404` | `INQUIRY_404` | 없는 문의 |
| `429` | `INQUIRY_429` | 같은 사람이 1시간에 5건 넘게 보냄 |

## MIBT v2 확장 계약 (2026-12-21)

기존 경로·인증·CSRF·응답 봉투는 유지한다. 위 v1 결과 예제는 과거 호환 응답이며 신규 응답은 아래 규칙을 추가 적용한다.

| 경로 | 권한 | 성공 응답 |
| --- | --- | --- |
| `GET /api/mibt/types` | 가입 완료 | 12개 `TypeRecommendation` 배열 |
| `PUT /api/projects/{projectId}/mibt-preference` | 프로젝트 소유자 + CSRF | 적용한 본인 결과 |
| `GET /api/projects/{projectId}/mibt-preference` | 프로젝트 구성원 | 적용 결과 또는 `null` |

PUT 본문은 `{ "resultId": 41 }`이다. 양의 정수만 허용한다. 다른 사용자 결과는 `403 MIBT_403`, 다른 프로젝트는 기존 `403 PROJECT_403` 또는 `404 PROJECT_404`를 사용한다. 없는 결과는 `404 MIBT_404`, 입력 형식 오류는 `400 COMMON_400`이다. 프로젝트 소유자를 행 잠금 후 확인하고 결과 소유권을 검증한다. 적용은 추천 기준 연결만 저장하고 배치·설정은 수정하지 않는다.

문항 응답에 `testVersion` 추가: QUICK 1, DETAILED 2. 제출은 조회한 `questionVersion`을 그대로 보낸다. 신규 정밀 버전은 `detailed-v2`이며 기존 `detailed-v1` 제출은 400이다.

신규 결과(제출·상세·최근·이력·프로젝트 조회 공통)에 다음 필드가 추가된다.

```json
{
  "testVersion": 2,
  "typeVersion": "mibt-types-v1",
  "scoringVersion": "score-v2",
  "resultType": null,
  "recommendation": null,
  "tiedTypes": ["M01", "M03"],
  "nearbyTypes": ["M07"],
  "preference": {
    "primaryTypes": [{ "id": "M01", "name": "여백 수집가", "description": "...", "style": "미니멀", "materials": ["무광 마감", "매끈한 목재"], "keywords": ["숨은 수납", "직선 가구", "여백"], "colors": ["#F5F3EF", "#E0DDD6", "#A6A7A4", "#343434"], "imageUrl": "/mibt/images/v2/M01.webp" }],
    "secondaryTypes": [],
    "scores": { "M01": 70.00, "M03": 70.00, "M07": 63.33 },
    "types": []
  }
}
```

배열·점수는 축약한 예제다. 실제 `primaryTypes`에는 공동 대표 전부, `secondaryTypes`에는 `nearbyTypes` 전부, `types`·`scores`에는 12개 유형 전부가 포함된다. TypeRecommendation 필드는 위와 같다. 단독 1위일 때 기존 `resultType`·`recommendation` 필드는 유지한다. 공동 1위에서는 둘 다 `null`이다. `/api/users/me.latestMibtResult.type`도 신규 공동 결과는 `null`이다.

과거 결과의 단일 대표 등은 변경하지 않는다. 과거 점수는 저장된 적이 없으므로 `preference.scores={}`로 표시하고 현재 가중치로 복원하지 않는다. 신규/과거 이미지 경로를 구분하여 기존 표시를 보존한다. 점수는 확률이 아닌 독립적인 일치도이며 백엔드 저장값을 반환한다.


## 문의 사진·워크스페이스 첨부 (#189, 팀 요청 추가 결정)

Notion 원문에 없는 팀 요청이다. 기존 JSON 접수와 비회원 텍스트 문의는 유지한다.

- `POST /api/inquiries` JSON에 선택 `workspaceId`(양의 정수)를 추가한다. 사진이 있으면 `multipart/form-data`로 `request`(같은 JSON, application/json)와 반복 `photos` 파일 파트를 보낸다. 첨부는 로그인한 가입 완료 회원만 가능하다. OWNER/EDITOR/VIEWER 모두 본인이 접근 가능한 활성 워크스페이스를 연결할 수 있다.
- 사진은 최대 3장, 장당 10MiB, 실제 JPEG/PNG·5천만 화소 이하만 받는다. 서버가 공통 이미지 검증기로 디코딩하고 긴 변 최대 2048px JPEG로 변환해 메타데이터를 제거한 뒤 기존 비공개 FileStorage에 저장한다. MIME·파일명은 신뢰하지 않는다. 문의와 사진 메타데이터는 같은 트랜잭션이며 실패하면 저장 파일을 정리한다.
- 관리자 문의 응답에 `workspaceId: number|null`, `workspaceAvailable: boolean`, `photoCount: number`를 추가한다. 기존 문의는 null/false/0이다. 삭제된 프로젝트 ID는 참고 값으로 보존하되 조회는 불가하다.

| 메서드·경로 | 권한 | 응답 |
| --- | --- | --- |
| `GET /api/inquiries/{inquiryId}/photos` | 작성자 또는 현재 ADMIN | `200`, `data: [{id}]`; 파일 위치는 공개하지 않음 |
| `GET /api/inquiries/{inquiryId}/photos/{photoId}` | 작성자 또는 현재 ADMIN | `200 image/jpeg`, `Cache-Control: no-store`, `X-Content-Type-Options: nosniff` |
| `GET /api/admin/inquiries/{inquiryId}/workspace` | 현재 ADMIN + 해당 문의에 연결된 활성 워크스페이스 | `200`, `data: {workspaceId, pages}`; 현재 서버에 저장된 평면도 구조·가구 배치, 미저장 문서는 빈 페이지 |
| `GET /api/admin/inquiries/{inquiryId}/workspace/floor-plan-images/{imageId}` | 위 권한 + 현재 저장 페이지가 참조하는 이미지 | `200 image/png` 또는 `image/jpeg`, 캐시 금지; 임의 이미지 ID는 404 |

워크스페이스 조회는 문의 ID만 받고 프로젝트 ID를 임의로 지정할 수 없다. 프로젝트 멤버십·공유 토큰·실시간 세션을 생성하지 않는다. 기존 프로젝트 수정·초대·공유·버전 저장과 WebSocket 접속은 계속 기존 프로젝트 권한으로 검사한다. 관리자 역할 회수는 다음 요청부터 적용된다.

오류: 비로그인 첨부 `401 COMMON_401`, 타인 사진·미가입 첨부 `403 COMMON_403`, 접근 불가 워크스페이스 `403 PROJECT_403`, 없는/삭제된 워크스페이스 `404 PROJECT_404`, 없는 문의/해당 문의에 없는 사진/워크스페이스 미연결 `404 INQUIRY_404`, 잘못된 사진·개수 `400 INQUIRY_PHOTO_400`, 파일·multipart 요청 크기 초과 `413 INQUIRY_PHOTO_413`.

## 회원탈퇴 (팀 요청 추가 결정)

- `POST /api/users/me/withdrawal`: 가입 완료 본인 + 기존 CSRF. 요청 `{ "confirmation": "나이사 탈퇴하겠습니다." }`, 성공 `204`(본문 없음, 캐시 금지).
- 서버의 현재 닉네임 뒤 **한 칸**과 `탈퇴하겠습니다.`를 붙인 문구와 정확히 같아야 한다. 앞뒤 공백 제거·문구 정규화를 하지 않는다. 인증된 ID만 사용하며 본문에 담은 ID·닉네임으로 대상을 바꾸지 않는다. 계정 행을 잠근 상태에서 검증하므로 닉네임 변경과 직렬화된다.
- 확인 문구 불일치는 `400 USER_WITHDRAWAL_400`, 미로그인·탈퇴 계정은 `401 COMMON_401`, 미가입 완료는 `403 USER_403`, 진행 중 거래는 `409 USER_WITHDRAWAL_409`. CSRF·입력 길이는 기존 검증을 적용한다.
- 사용자 확인 정책: 계정만 `withdrawn_at`으로 비활성화하고 모든 관련 데이터를 보존한다. 소유 프로젝트·참여자·평면도·가구·공유·문의/사진·거래/리뷰·MIBT·AI 이력을 자동 삭제하거나 소유권 이전하지 않는다. 기존 협업·공유 계약은 유지한다. 보존 기간, 소유권 이전, 최종 삭제·익명화, 재가입·복구 정책은 별도 확인이 필요하다.
- 진행 중 거래는 소유 프로젝트의 `OPEN` 견적 요청, 소유 프로젝트 또는 관리 업체의 아직 유효한 `SUBMITTED` 견적(`OPEN`/`CLOSED` 요청), 요청자·관리 업체의 `PENDING`/`CONFIRMED`/`CANCEL_PENDING`/`IN_PROGRESS` 매칭이다. 먼저 취소·철회·완료해야 탈퇴할 수 있다. 작성 중 요청·취소·철회·완료 이력은 보존하며 탈퇴를 막지 않는다.
- 탈퇴는 프로젝트·업체·계정 잠금 후 거래 상태와 현재 문구를 확인하고, 계정 비활성화와 전체 기기의 Refresh Token 폐기를 같은 트랜잭션으로 처리한다. 갱신은 계정→토큰 잠금으로 탈퇴와 직렬화해 이후 유효 토큰을 남기지 않는다.
- 성공 시 Refresh/Handoff/세션 쿠키와 현재 서버 세션을 정리한다. 보호 API는 매 요청의 활성 계정 확인으로 이전 Access Token과 다른 기기 세션도 차단한다. 로그인·토큰 갱신·handoff 교환 역시 탈퇴 계정을 거부하며, 열린 워크스페이스 연결은 커밋 후 닫는다. 기존 아이디·소셜 연결은 보존하여 같은 계정의 자동 재활성화를 막는다.
