# 패키지 매니저 npm → pnpm 전환 (#33)

측정일: 2026-12-11

## 결론

같은 버전의 패키지를 설치하는 시간이 중앙값 42.2초에서 14.9초로 약 65% 줄었다. `node_modules` 크기와 파일 수는 거의 같다. pnpm은 파일을 PC 공용 저장소에 한 번만 두고 프로젝트에는 하드 링크로 연결하므로, 같은 패키지를 쓰는 다른 프로젝트가 있으면 디스크를 추가로 거의 쓰지 않는다.

| 항목 | 전: `npm ci` | 후: `pnpm install --frozen-lockfile` | 차이 |
| --- | ---: | ---: | ---: |
| 설치 시간 1·2·3회 | 45.3·42.2·33.7초 | 14.9·24.2·14.4초 | |
| 설치 시간 중앙값 | 42.2초 | **14.9초** | -64.7% |
| `node_modules` 파일 수 | 17,530개 | 17,731개 | +201개 |
| `node_modules` 크기 | 300.0MB | 299.1MB | -0.9MB |
| 그중 공용 저장소와 하드 링크로 이어진 파일 | 없음 | 17,245개, 298.3MB | |
| 이 프로젝트에만 있는 파일 | 17,530개, 300.0MB | 486개, 0.8MB | |
| 잠금 파일 | `package-lock.json` 8,586줄, 299,750바이트 | `pnpm-lock.yaml` 5,411줄, 185,169바이트 | -38.2% |

- 설치된 패키지는 바꾸기 전과 같다. `pnpm import`로 옮긴 뒤 두 잠금 파일을 비교했다. npm 쪽에만 있는 6개는 Tailwind의 wasm 대체 패키지 안에 함께 묶여 오는 것(`inBundle`)이고, 나머지 564개는 이름과 버전이 모두 같다.
- 바꾼 뒤에도 `scripts/verify-frontend.ps1`가 통과했다. 린트, 타입 검사, 테스트 493개, 프로덕션 빌드, Storybook 빌드를 실행한다.
- `node_modules` 크기는 파일 크기를 더한 값이다. pnpm 쪽 파일은 대부분 공용 저장소(`E:\.pnpm-store`)와 하드 링크로 이어져 있다. 예를 들어 `vue/compiler-sfc/package.json`은 링크 수가 13이고, 이 PC의 다른 pnpm 프로젝트들도 같은 파일 하나를 함께 쓴다. 그래서 이 프로젝트 때문에 새로 쓰는 디스크는 공용 저장소에 처음 들어간 패키지와 링크되지 않은 파일 0.8MB뿐이다. 링크 여부는 Node.js `fs.statSync`의 `nlink`로 셌다.
- pnpm 2회차는 24.2초로 다른 두 번보다 10초쯤 느렸다. 원인은 따로 확인하지 않았다.

## 전환하면서 보완한 것

pnpm은 npm과 동작이 달라 그대로 바꾸면 안 되는 부분이 있었다.

| npm에서는 | pnpm에서는 | 보완 |
| --- | --- | --- |
| `package.json`의 `workspaces`로 `@naisa/ui`를 연결한다 | `workspaces`를 읽지 않는다 | `pnpm-workspace.yaml`에 `packages/*`를 적었다 |
| `"@naisa/ui": "^0.0.0"`도 워크스페이스에서 찾는다 | 기본 설정에서는 레지스트리에서 찾으려 한다 | `workspace:*`로 바꿨다 |
| 설치 스크립트를 모두 실행한다 | pnpm 10은 허용한 패키지만 실행한다 | npm에서 실행되던 `esbuild`만 `onlyBuiltDependencies`에 넣었다 |
| 선언하지 않은 패키지도 상위 `node_modules`에서 찾아 쓴다 | 선언한 패키지만 쓰는 것이 원칙이다 | `packages/ui` 스토리가 쓰던 `storybook`, `@storybook/vue3-vite`를 `packages/ui`에 선언했다 |
| `npm ci`가 잠금 파일과 다르면 실패한다 | `pnpm install --frozen-lockfile`가 같은 역할이다 | CI, 검증 스크립트, Dockerfile을 바꿨다 |
| 버전을 고정하는 별도 설정이 없다 | `packageManager`를 corepack과 CI가 읽는다 | `pnpm@10.34.7`로 고정했다 |

선언하지 않은 패키지는 `src`, `packages`, `tools`, `.storybook`과 설정 파일 156개의 import를 각 `package.json`과 대조해 찾았다.

## 사용한 도구

| 도구 | 버전 | 용도 |
| --- | --- | --- |
| npm | 10.9.2 | 전 설치(`npm ci --no-audit --no-fund`) |
| pnpm | 10.34.7 | 후 설치, `pnpm import`로 잠금 파일 변환 |
| Node.js | 22.14.0 | 두 매니저 실행 |
| [install.mjs](../../frontend/tools/measure/install.mjs) | 이 저장소 | 설치를 반복하며 시간과 `node_modules` 크기를 잼 |

## 측정 방법

- 환경: Windows 11 Pro, Intel Core Ultra 5 125H, 메모리 32GB. 프로젝트와 pnpm 저장소는 같은 E 드라이브에 둔다. 드라이브가 다르면 하드 링크 대신 복사하므로 결과가 달라진다.
- `main`(전)과 이 브랜치(후)의 `frontend`를 `git archive`로 각각 빈 폴더에 풀었다. 지금 쓰는 `node_modules`에는 영향을 주지 않는다.
- 두 매니저 모두 이미 한 번 이상 설치해 캐시가 찬 상태에서 쟀다. 매번 `node_modules`를 지우고 설치한다.
- 표의 수치는 같은 코드를 임시 폴더에서 돌려 얻었고, 저장소에 넣은 스크립트로 pnpm 설치를 한 번 더 돌려 같은 결과(16.8초, 17,731개, 299.1MB)가 나오는 것을 확인했다.

```bash
node tools/measure/install.mjs <main 복사본>/frontend 3 -- npm ci --no-audit --no-fund
node tools/measure/install.mjs <브랜치 복사본>/frontend 3 -- pnpm install --frozen-lockfile
```

## 이 측정으로 알 수 없는 것

- 캐시가 빈 첫 설치 시간. 내려받기 속도에 따라 크게 달라진다.
- CI 실행 시간. CI는 캐시 방식(`actions/setup-node`의 npm·pnpm 캐시)도 함께 바뀌어, PR의 CI 결과로 따로 확인해야 한다.
- 반복 횟수가 3번이라 편차가 크다. 특히 pnpm 2회차처럼 튀는 값이 있다.
- Docker 이미지 빌드. 이 PC에 Docker가 없어 CI의 Docker 통합 검사로 확인한다.
