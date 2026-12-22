#!/usr/bin/env bash
# EC2에서 운영 컨테이너를 새 코드로 다시 띄운다. 수동 배포와 GitHub Actions 배포가 같이 쓴다.
#   deploy/deploy.sh            # origin/main 최신으로
#   deploy/deploy.sh <커밋 SHA>  # 특정 커밋으로
set -euo pipefail

# git reset이 실행 중에 이 파일을 바꿔도 꼬이지 않게, 전체를 함수로 먼저 읽고 실행한다.
main() {
  APP_DIR=${APP_DIR:-/opt/naisa}
  TARGET=${1:-origin/main}
  cd "$APP_DIR"

  if [ ! -f .env ]; then
    echo "[deploy] $APP_DIR/.env가 없습니다. deploy/prod.env.example을 복사해 채우세요." >&2
    exit 1
  fi

  # 서버에서 고친 파일은 남기지 않는다. .env와 .local은 git이 무시하므로 그대로 남는다.
  git fetch --quiet origin main
  git reset --hard --quiet "$TARGET"
  echo "[deploy] $(git log --oneline -1)"

  compose() { docker compose -f compose.yaml -f compose.prod.yaml "$@"; }

  compose config --quiet
  compose up -d --build --remove-orphans
  docker image prune -f >/dev/null

  # 백엔드·프론트 healthcheck가 통과할 때까지 기다린다.
  for i in $(seq 1 60); do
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

main "$@"
exit
