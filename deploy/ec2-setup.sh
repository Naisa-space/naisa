#!/usr/bin/env bash
# EC2(Ubuntu 24.04) 처음 한 번 실행한다. Docker 설치, 스왑 추가, 배포 파일 받기까지 한다.
# 서버에서는 빌드하지 않으므로 저장소는 compose·deploy 파일을 처음 받는 데만 쓴다. 이후 갱신은 GitHub Actions가 한다.
#   curl -fsSL https://raw.githubusercontent.com/Naisa-space/naisa/main/deploy/ec2-setup.sh | bash
set -euo pipefail

APP_DIR=${APP_DIR:-$HOME/naisa}
REPO_URL=${REPO_URL:-https://github.com/Naisa-space/naisa.git}
SWAP_SIZE=${SWAP_SIZE:-4G}

if ! command -v docker >/dev/null 2>&1; then
  echo "[setup] Docker 설치"
  sudo apt-get update -y
  sudo apt-get install -y ca-certificates curl git
  sudo install -m 0755 -d /etc/apt/keyrings
  sudo curl -fsSL https://download.docker.com/linux/ubuntu/gpg -o /etc/apt/keyrings/docker.asc
  sudo chmod a+r /etc/apt/keyrings/docker.asc
  echo "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu $(. /etc/os-release && echo "$VERSION_CODENAME") stable" \
    | sudo tee /etc/apt/sources.list.d/docker.list >/dev/null
  sudo apt-get update -y
  sudo apt-get install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
  sudo usermod -aG docker "$USER"
fi

# 백엔드 이미지 빌드(Gradle)는 메모리를 많이 쓴다. 작은 인스턴스에서 멈추지 않게 스왑을 둔다.
if ! swapon --show | grep -q /swapfile; then
  echo "[setup] 스왑 ${SWAP_SIZE} 추가"
  sudo fallocate -l "$SWAP_SIZE" /swapfile
  sudo chmod 600 /swapfile
  sudo mkswap /swapfile
  sudo swapon /swapfile
  echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab >/dev/null
fi

if [ ! -f "$APP_DIR/compose.prod.yaml" ]; then
  echo "[setup] 배포 파일 받기: $APP_DIR"
  mkdir -p "$APP_DIR"
  git clone --depth 1 "$REPO_URL" "$APP_DIR"
fi

if [ ! -f "$APP_DIR/.env" ]; then
  cp "$APP_DIR/deploy/prod.env.example" "$APP_DIR/.env"
  chmod 600 "$APP_DIR/.env"
fi

echo "[setup] 끝. 다음 순서:"
echo "  1) 다시 로그인해서 docker 그룹을 적용 (exit 후 재접속)"
echo "  2) $APP_DIR/.env 값을 채움"
echo "  3) $APP_DIR/deploy/deploy.sh 실행"
