#!/usr/bin/env bash
# EC2에서 운영 컨테이너(db·backend·caddy)를 새 이미지로 다시 띄운다. 서버에서는 빌드하지 않는다.
#
#   bash ~/naisa/deploy/deploy.sh            # backend 이미지 latest
#   bash ~/naisa/deploy/deploy.sh <커밋 SHA>  # 그 커밋으로 만든 backend 이미지
#
# GitHub Actions는 새 설정 파일을 $APP_DIR/.deploy-incoming에 올리고 그 안의 이 스크립트를 실행한다.
# 그러면 compose·Caddyfile·스크립트를 갱신하는데, 서버에서 고친 파일은 .deploy-backup/<시각>/에 먼저 남긴다.
# 서버마다 다른 값(FRONTEND_BASE_URL 등)은 파일이 아니라 .env에 둔다.
set -euo pipefail

# 실행 중에 이 파일이 바뀌어도 꼬이지 않게, 전체를 함수로 먼저 읽고 실행한다.
main() {
  local script_dir
  script_dir=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
  # 기본 위치: 이 스크립트가 <APP_DIR>/deploy/ 또는 <APP_DIR>/.deploy-incoming/deploy/에 있다.
  local default_dir
  default_dir=$(cd "$script_dir/.." && pwd)
  case "$default_dir" in */.deploy-incoming) default_dir=$(dirname "$default_dir") ;; esac
  APP_DIR=${APP_DIR:-$default_dir}
  local tag=${1:-latest}
  local incoming="$APP_DIR/.deploy-incoming"
  cd "$APP_DIR"
  echo "[deploy] 위치 $APP_DIR, backend 이미지 태그 $tag"

  if [ ! -f .env ]; then
    echo "[deploy] $APP_DIR/.env가 없습니다. deploy/prod.env.example을 복사해 채우세요." >&2
    exit 1
  fi

  if [ -d "$incoming" ]; then
    sync_files "$incoming"
    rm -rf "$incoming"
  fi

  compose() { BACKEND_TAG="$tag" docker compose -f compose.yaml -f compose.prod.yaml "$@"; }

  compose config --quiet
  compose pull --quiet db backend caddy
  compose up -d --no-build --remove-orphans
  docker image prune -f >/dev/null

  # healthcheck가 있는 컨테이너(db·backend)가 정상이 될 때까지 기다린다.
  local unhealthy=""
  for _ in $(seq 1 60); do
    unhealthy=$(compose ps --format '{{.Service}} {{.Health}}' | awk '$2 != "" && $2 != "healthy"' || true)
    if [ -z "$unhealthy" ]; then
      echo "[deploy] 모든 컨테이너 정상"
      compose ps
      exit 0
    fi
    sleep 5
  done

  echo "[deploy] 5분 안에 정상이 되지 않았습니다:" >&2
  echo "$unhealthy" >&2
  compose logs --tail 80 backend >&2
  exit 1
}

# 올라온 설정 파일로 바꾼다. 내용이 다른 기존 파일은 백업한다. .env와 .local은 건드리지 않는다.
sync_files() {
  local from=$1 backup="" file
  for file in compose.yaml compose.prod.yaml deploy/Caddyfile deploy/deploy.sh deploy/ec2-setup.sh deploy/prod.env.example; do
    [ -f "$from/$file" ] || continue
    if [ -f "$file" ] && ! cmp -s "$from/$file" "$file"; then
      backup=${backup:-.deploy-backup/$(date +%Y%m%d-%H%M%S)}
      mkdir -p "$backup/$(dirname "$file")"
      cp -p "$file" "$backup/$file"
    fi
    mkdir -p "$(dirname "$file")"
    cp "$from/$file" "$file"
  done
  chmod +x deploy/*.sh 2>/dev/null || true
  if [ -n "$backup" ]; then
    echo "[deploy] 바뀐 설정 파일을 $APP_DIR/$backup 에 백업했습니다."
  fi
}

main "$@"
exit
