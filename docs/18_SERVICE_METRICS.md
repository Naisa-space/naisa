# 서비스 지표: 방문자 통계와 부하 테스트

운영 중인 서비스(https://naisa-psi.vercel.app, API https://naisa-app.duckdns.org)의 이용 규모와 서버 한계를 재고 남기는 방법이다. 방문자 통계는 관리자 화면 `/admin/visits`에서 보고(#185), 부하 테스트 결과는 화면에 보이지 않는다.

## 1. 방문자 통계 (#177)

### 무엇을 세나

| 값 | 뜻 |
| --- | --- |
| 금일 방문자 수 | 그날(한국 날짜) 한 번 이상 들어온 사람 수. 같은 사람은 하루 한 번 |
| 회원 방문자 수 | 그중 로그인한 상태로 들어온 사람 |
| 신규 방문자 수 | 그날 처음 온 사람 |
| 누적 방문자 수 | 지금까지 한 번이라도 온 사람 |
| 가입 수 / 누적 회원 수 | 그날 만들어진 계정 / 그날까지의 전체 계정 |

- 익명 방문자는 브라우저에 저장한 무작위 ID로, 로그인한 사람은 회원 번호로 센다. 그래서 같은 사람이라도 다른 브라우저·기기, 로그인 전과 후는 따로 셀 수 있다.
- 서버에는 해시만 남아 누구인지 되돌릴 수 없다. IP·브라우저 정보는 저장하지 않는다.
- 화면 JS가 실행돼야 세므로 검색 로봇 대부분은 빠진다.
- 부하 테스트 계정(`loadtest01`)은 누적 회원 수에 1명으로 들어간다. 부하 테스트는 방문 기록 API를 부르지 않는다.

### 언제 저장되나

- 방문은 들어오는 즉시 날짜별로 남는다(`site_visit`).
- 매일 한국 시간 0시 5분에 서버가 전날 값을 하루 한 줄로 저장한다(`daily_visit_stat`). 서버가 그 시각에 꺼져 있었으면 다음 실행 때 최근 7일 중 빠진 날을 채운다.
- 날짜별 원본 방문 기록은 90일 뒤 지우지만 하루 집계는 계속 남는다.

### 보는 방법

**A. 관리자 화면 (권장, #185)**: 관리자 계정으로 로그인한 뒤 https://naisa-psi.vercel.app/admin/visits (관리자 메뉴 `방문자 통계`)를 연다. 오늘 방문자·회원 방문자·신규 방문자·가입·누적 방문자·누적 회원 카드와 날짜별 기록 표가 나온다.

**B. 관리자 API**: 같은 값을 JSON으로 받으려면 관리자 계정으로 로그인한 상태에서 연다.

```text
GET https://naisa-app.duckdns.org/api/admin/visit-stats              # 오늘까지 30일
GET https://naisa-app.duckdns.org/api/admin/visit-stats?from=2026-12-01&to=2026-12-31
```

응답의 `data.days`가 저장된 날짜별 집계, `data.today`가 아직 집계 전인 오늘의 현재 값이다. 필드 설명은 [API 명세](07_API_SPEC.md#방문자-통계-177)에 있다. 브라우저 개발자 도구의 네트워크 탭이나 관리자 토큰을 넣은 `curl`로 확인한다.

**C. 서버 DB 직접 조회**: AWS 콘솔 → EC2 → 인스턴스 → 연결 → EC2 Instance Connect로 서버 터미널을 연다.

```bash
cd ~/naisa
alias dc='docker compose -f compose.yaml -f compose.prod.yaml'
# 최근 30일 집계
dc exec db sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" naisa -e "SELECT * FROM daily_visit_stat ORDER BY stat_date DESC LIMIT 30"'
# 오늘 지금까지 방문자 수
dc exec db sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" naisa -e "SELECT COUNT(*) FROM site_visit WHERE visit_date = CURDATE()"'
# CSV로 받아 두기
dc exec db sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" naisa -B -e "SELECT * FROM daily_visit_stat ORDER BY stat_date"' | tr '\t' ',' > visit-stats-$(date +%F).csv
```

DB 서버 시간대는 UTC이므로 `CURDATE()`는 한국 오전 9시에 날짜가 바뀐다. 정확한 오늘 값은 A의 `data.today`를 본다.

## 2. 부하 테스트

[k6](https://k6.io)로 가상 사용자를 단계적으로 늘려 운영 API가 버티는 동시 사용자 수를 잰다. 스크립트는 `perf/k6/api-load.js`다.

### 시나리오

- 시작할 때 부하 테스트 계정으로 한 번 로그인하고, 모든 가상 사용자가 같은 토큰을 쓴다. BCrypt 로그인을 반복하면 로그인 계산만 재게 된다.
- 가상 사용자 한 명은 1초 쉬고 요청 하나를 보내기를 되풀이한다. 요청 비율은 공개 API(`/api/auth/csrf`) 30%, 내 정보(`/api/users/me`) 30%, 프로젝트 목록(`/api/projects`) 25%, MIBT 유형 이미지 15%다.
- 단계마다 20초씩 사용자 수를 늘린다. 토큰이 3분이면 만료되므로 단계는 7개 이내다.
- 실패율 5% 또는 전체 p95 3초를 넘으면 10초 뒤 자동으로 멈춰 운영 서버를 보호한다. 요청별 p95 1초는 기록용 기준이다.

### 실행

1. k6 실행 파일을 받는다(설치 없이 쓰려면 [GitHub 릴리스](https://github.com/grafana/k6/releases)의 Windows zip을 `.local/tools/`에 푼다).
2. 부하 테스트 계정을 `.local/loadtest-credentials.properties`에 둔다(저장소에 올리지 않는다).

   ```properties
   LOADTEST_ID=loadtest01
   LOADTEST_PASSWORD=<비밀번호>
   ```

3. Git Bash에서 실행한다. 결과는 `perf/results/<시각>/`의 `summary.md`(요약)와 `summary.json`(전체 지표)에 남고 저장소에는 올라가지 않는다.

   ```bash
   set -a; . ./.local/loadtest-credentials.properties; set +a
   OUT="perf/results/$(date +%Y%m%d-%H%M%S)"; mkdir -p "$OUT"
   OUT_DIR="$OUT" STEPS=10,25,50,100,150,200 ./.local/tools/k6-*/k6.exe run perf/k6/api-load.js
   ```

- 시연이나 실제 사용자가 많은 시간은 피한다. 서버(t3.micro, 메모리 1GB)에 API·DB·Caddy가 함께 있어 한계에서는 다른 사용자도 느려진다.
- 서버 CPU·메모리는 같은 시간대의 AWS 콘솔 CloudWatch(EC2 → 모니터링)로 함께 본다.
- 측정한 PC의 네트워크도 결과에 들어간다. 같은 PC에서 재야 비교할 수 있다.
- 결과 요약을 남길 때는 `docs/measurements/`에 날짜와 조건을 적어 옮긴다.
