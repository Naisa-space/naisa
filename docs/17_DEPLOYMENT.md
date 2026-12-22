# 운영 배포 (Vercel + AWS EC2)

화면은 Vercel이, API는 EC2가 맡는다. EC2에는 Docker Compose로 db·backend·caddy만 띄우고, Caddy가 HTTPS를 맡는다. main의 CI가 통과하면 GitHub Actions가 EC2에 SSH로 들어가 같은 커밋으로 다시 띄운다. Vercel은 Git 연동으로 따로 배포한다.

## 1. 구성

```text
브라우저 ──HTTPS──▶ Vercel (https://naisa-psi.vercel.app)          정적 화면
   │
   └─────HTTPS──▶ Caddy(:80, :443) ──▶ backend(:8080) ──▶ MySQL(:3306)
        (https://naisa-app.duckdns.org)  /api, WebSocket, OAuth, /mibt/images
```

| 위치 | 주소 |
| --- | --- |
| 화면(Vercel) | `https://naisa-psi.vercel.app` |
| API(EC2, 인스턴스 `i-080ecaa307e74f016`) | `https://naisa-app.duckdns.org` |

| 파일 | 역할 |
| --- | --- |
| `compose.yaml` | 로컬·CI와 같은 서비스 정의 |
| `compose.prod.yaml` | 운영 덮어쓰기. frontend는 `frontend` 프로필로 빼서 띄우지 않는다. DB·backend 포트를 닫고 Caddy만 80/443을 연다. 크로스사이트 보안 쿠키, 재시작 정책, 필수 비밀값 검사 |
| `deploy/Caddyfile` | Let's Encrypt 인증서 자동 발급, HTTP→HTTPS, HSTS, 업로드 12MB, backend로 직접 연결, 공유 링크 조회의 인증 헤더 제거 |
| `frontend/vercel.json` | Vercel에서 새로고침해도 화면 경로가 404가 되지 않게 모든 경로를 `index.html`로 보낸다 |
| `deploy/prod.env.example` | 서버 `.env` 예시 |
| `deploy/ec2-setup.sh` | 처음 한 번: Docker 설치, 스왑 4GB, 저장소 받기, `.env` 만들기 |
| `deploy/deploy.sh` | 배포: 지정 커밋으로 맞추고 빌드·재시작, healthcheck 대기 |
| `.github/workflows/deploy.yml` | main CI 성공 뒤 자동 배포, 수동 실행도 가능 |

- backend는 Caddy가 넘긴 `X-Forwarded-Proto`와 `SERVER_FORWARD_HEADERS_STRATEGY=native`로 HTTPS 요청임을 안다.
- 로컬·CI처럼 frontend까지 한 번에 띄워야 하면 `--profile frontend`를 붙인다.
- 공동 편집 상태가 backend 메모리에 있으므로 backend는 한 대만 띄운다([아키텍처](05_ARCHITECTURE.md)).

## 2. 화면과 API가 다른 사이트일 때

`vercel.app`과 `duckdns.org`는 서로 다른 사이트다. 그래서 다음을 지킨다.

- 인증 쿠키(`NAISA_REFRESH`, `NAISA_ACCESS_HANDOFF`)와 CSRF 쿠키(`XSRF-TOKEN`)를 `SameSite=None; Secure`로 보낸다(`AUTH_COOKIE_SAME_SITE=None`). `Lax`면 Vercel 화면이 부르는 API 요청에 쿠키가 실리지 않아 카카오·아이디 로그인 모두 유지되지 않는다. `None`인데 `AUTH_COOKIE_SECURE=true`가 아니면 backend가 시작하지 않는다.
- CSRF 토큰은 `GET /api/auth/csrf` 응답 본문으로 받으므로 화면이 다른 도메인의 쿠키를 읽을 필요는 없다.
- OAuth 세션 쿠키(`NAISA_SESSION`)는 API 도메인 안에서만 오가므로 `Lax` 그대로 둔다.
- 백엔드가 내려주는 상대 경로 이미지(`/mibt/images/...`)는 화면이 `VITE_BACKEND_BASE_URL`을 붙여 부른다.
- Safari처럼 제3자 쿠키를 막는 브라우저에서는 로그인이 풀릴 수 있다. 막히면 화면과 API를 같은 도메인 아래(예: `naisa.example.com`과 `api.naisa.example.com`)로 옮기고 `AUTH_COOKIE_SAME_SITE=Lax`로 되돌린다.

### Vercel 설정

| 항목 | 값 |
| --- | --- |
| Root Directory | `frontend` |
| Build Command / Output | `pnpm build` / `dist` |
| `VITE_API_BASE_URL` | `https://naisa-app.duckdns.org/api` |
| `VITE_BACKEND_BASE_URL` | `https://naisa-app.duckdns.org` |

환경변수는 빌드할 때 들어가므로 바꾼 뒤 다시 배포한다.

### 카카오 개발자 콘솔

- 플랫폼 > Web 사이트 도메인: `https://naisa-psi.vercel.app`, `https://naisa-app.duckdns.org`
- 카카오 로그인 > Redirect URI: `https://naisa-app.duckdns.org/login/oauth2/code/kakao`(백엔드가 `https://<DOMAIN>/login/oauth2/code/kakao`로 만든다)

## 3. EC2 준비

| 항목 | 값 |
| --- | --- |
| AMI | Ubuntu Server 24.04 LTS |
| 인스턴스 | 지금은 t3.micro(1GB). backend 이미지 빌드에 스왑(4GB)이 꼭 필요하고 빌드가 느리다. 빌드가 멈추면 t3.small 이상으로 올린다 |
| 디스크 | gp3 30GB 이상 |
| 고정 IP | 탄력적 IP를 연결한다. IP가 바뀌면 도메인·카카오 설정을 다시 해야 한다 |
| 보안 그룹 | 22(내 IP만), 80, 443(TCP), 443(UDP, HTTP/3) |

API 도메인은 DuckDNS(`naisa-app.duckdns.org`)를 탄력적 IP로 연결해 쓴다. 도메인이 없으면 `<탄력적 IP>.sslip.io`도 Let's Encrypt 인증서를 받을 수 있다.

## 4. 처음 배포

```bash
ssh -i <키.pem> ubuntu@<탄력적 IP>
curl -fsSL https://raw.githubusercontent.com/Naisa-space/naisa/main/deploy/ec2-setup.sh | bash
exit                       # docker 그룹 적용을 위해 다시 접속
ssh -i <키.pem> ubuntu@<탄력적 IP>
nano /opt/naisa/.env       # deploy/prod.env.example 설명대로 채운다
bash /opt/naisa/deploy/deploy.sh
```

- 띄우는 서비스는 db·backend·caddy 셋이다. frontend는 프로필로 빠져 있어 빌드하지 않는다.
- 첫 빌드는 Gradle 테스트까지 돌아서 t3.micro에서는 20분 넘게 걸릴 수 있다.
- 끝나면 `https://<DOMAIN>/api/auth/csrf`가 200인지 본다. 인증서는 Caddy가 받아 둔다. 80/443이 막혀 있으면 발급에 실패한다.
- 서버에서 저장소 파일을 직접 고쳤다면 `deploy.sh`가 `git reset --hard`로 되돌린다. 바꿀 값은 `.env`에만 둔다.

## 5. GitHub Actions 자동 배포

수동 배포가 한 번 성공한 뒤에 켠다. 켜기 전에는 워크플로가 건너뛴다.

1. EC2에서 배포 전용 키를 만든다.
   ```bash
   ssh-keygen -t ed25519 -N '' -f ~/.ssh/github_deploy
   cat ~/.ssh/github_deploy.pub >> ~/.ssh/authorized_keys
   cat ~/.ssh/github_deploy     # 이 개인키를 Secret에 넣고 서버에서는 지워도 된다
   ```
2. GitHub 저장소 Settings > Secrets and variables > Actions
   - Secrets: `EC2_HOST`(탄력적 IP 또는 도메인), `EC2_USER`(`ubuntu`), `EC2_SSH_KEY`(위 개인키 전체)
   - Variables: `DEPLOY_ENABLED` = `true`
3. 이후 main에 머지되면 CI 통과 뒤 `Deploy` 워크플로가 그 커밋으로 배포한다. Actions 탭의 `Deploy` > `Run workflow`로 수동 실행도 된다.

보안 그룹의 22번을 내 IP로만 열어 두면 GitHub Actions가 들어오지 못한다. 자동 배포를 쓰려면 22번을 열고 비밀번호 로그인은 꺼 둔다(Ubuntu AMI 기본값).

## 6. 운영 명령

서버의 `/opt/naisa`에서 실행한다.

```bash
alias dc='docker compose -f compose.yaml -f compose.prod.yaml'
dc ps                                  # 상태
dc logs -f --tail 100 backend          # 로그
bash deploy/deploy.sh <커밋 SHA>        # 특정 커밋으로 되돌리기
dc exec db sh -c 'mysqldump -uroot -p"$MYSQL_ROOT_PASSWORD" --single-transaction naisa' > backup-$(date +%F).sql
```

- DB와 업로드 파일은 Docker 볼륨(`naisa_mysql-data`, `naisa_file-data`)에 있다. `dc down -v`는 이 데이터를 지우므로 쓰지 않는다.
- `caddy-data` 볼륨을 지우면 인증서를 다시 받는다. 짧은 시간에 여러 번 지우면 Let's Encrypt 발급 한도에 걸린다.
- `.env`와 `.local/`은 git이 무시하므로 배포 때 덮어써지지 않는다.

### 아이디·비밀번호 로그인

로그인 화면의 아이디·비밀번호 폼(시연 로그인, #134)은 운영에서도 기본으로 켜 둔다. 카카오 로그인과 함께 보인다.

- 계정(`demo-user`, `demo-partner-a`, `demo-partner-b`, `demo-admin`)과 임시 비밀번호는 첫 기동 때 서버의 `/opt/naisa/.local/demo-credentials.properties`에 만들어진다. 비밀번호는 이 파일에서만 확인하고 저장소나 채팅에 옮기지 않는다.
- 끄려면 `.env`에 `DEMO_LOGIN_ENABLED=false`를 두고 `bash deploy/deploy.sh`로 다시 띄운다.

## 7. 로컬에서 운영 구성 확인

가짜 값으로 `.env` 대신 쓸 파일을 만들고 다른 프로젝트 이름으로 띄운다. `DOMAIN=localhost`면 Caddy가 자체 인증서를 쓴다. `FRONTEND_BASE_URL`에는 아무 https 주소나 넣는다.

```bash
docker compose -p naisaprod --env-file <가짜값.env> -f compose.yaml -f compose.prod.yaml up -d --build --wait
curl -k https://localhost/api/auth/csrf
docker compose -p naisaprod --env-file <가짜값.env> -f compose.yaml -f compose.prod.yaml down -v
```
