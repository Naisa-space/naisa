#!/usr/bin/env bash
# DB 준비 확인 방식별로, healthy가 된 순간 앱 계정으로 TCP 접속이 되는지 잰다.
# 사용법: scripts/measure-db-health.sh [반복 횟수]   결과는 CSV로 출력한다.
set -euo pipefail

runs="${1:-20}"
name="naisa-measure-db-$$"
trap 'docker rm --force --volumes "$name" >/dev/null 2>&1 || true' EXIT

# 측정 중 시각이 보정돼도 영향받지 않도록 부팅 뒤 경과 시간을 쓴다.
now_ms() { awk '{ printf "%d", $1 * 1000 }' /proc/uptime; }

# 준비 확인과 별개로 backend처럼 컨테이너 주소에 앱 계정으로 접속한다.
can_login() {
  docker exec "$name" sh -c \
    'mysql --protocol=tcp -h "$(hostname -i)" -unaisa -pnaisa naisa -e "SELECT 1"' >/dev/null 2>&1
}

measure() {
  local check="$1" run="$2" health="$3" start healthy ready login=no
  docker rm --force --volumes "$name" >/dev/null 2>&1 || true
  start="$(now_ms)"
  # compose.yaml의 db 설정과 같은 값을 쓴다.
  docker run --detach --name "$name" \
    --env MYSQL_DATABASE=naisa --env MYSQL_USER=naisa --env MYSQL_PASSWORD=naisa \
    --env MYSQL_ROOT_PASSWORD=root --env TZ=Asia/Seoul \
    --health-cmd "$health" --health-interval 5s --health-timeout 5s \
    --health-retries 20 --health-start-period 20s \
    mysql:8.4 --character-set-server=utf8mb4 --collation-server=utf8mb4_unicode_ci >/dev/null

  local deadline=$((SECONDS + 120))
  until [ "$(docker inspect --format '{{.State.Health.Status}}' "$name")" = healthy ]; do
    [ "$SECONDS" -lt "$deadline" ] || { echo "timeout: healthy" >&2; return 1; }
    sleep 0.1
  done
  healthy="$(now_ms)"
  if can_login; then login=yes; fi
  until can_login; do
    [ "$SECONDS" -lt "$deadline" ] || { echo "timeout: login" >&2; return 1; }
    sleep 0.1
  done
  ready="$(now_ms)"
  echo "$check,$run,$((healthy - start)),$login,$((ready - start))"
}

docker pull --quiet mysql:8.4 >&2
echo "check,run,healthy_ms,login_when_healthy,login_ready_ms"
for run in $(seq 1 "$runs"); do
  measure socket "$run" 'mysqladmin ping -h localhost -uroot -p$MYSQL_ROOT_PASSWORD --silent'
  measure tcp "$run" 'mysqladmin ping -h 127.0.0.1 --protocol=tcp -uroot -p$MYSQL_ROOT_PASSWORD --silent'
done
