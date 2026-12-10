# DB 준비 확인 방식 비교 (#24)

측정일: 2026-12-11

## 결론

기존 방식은 40번 중 9번, DB에 접속할 수 없는데도 준비된 것으로 처리했다. TCP로 바꾼 뒤에는 40번 중 한 번도 없었다.

| 준비 확인 방식 | 1차(20번) | 2차(20번) | 합계 |
| --- | ---: | ---: | ---: |
| 기존: `mysqladmin ping -h localhost`(소켓) | 9번 | 0번 | **9/40 (22.5%)** |
| 변경: `mysqladmin ping -h 127.0.0.1 --protocol=tcp` | 0번 | 0번 | **0/40 (0%)** |

숫자는 컨테이너가 `healthy`가 된 순간 앱 계정으로 로그인하지 못한 횟수다.

- 1차에서 기존 방식이 잘못 판정한 9번은 모두 시작 5~6초 뒤의 첫 확인에서 나왔다. 실제 로그인은 그보다 약 3.2~4.4초 뒤에 됐다.
- 2차에서는 두 방식 모두 첫 확인 때 이미 DB가 준비돼 차이가 없었다. 문제가 생기는지는 실행 환경의 속도에 달려 있다.

## 사용한 도구

| 도구 | 버전 | 용도 |
| --- | --- | --- |
| GitHub Actions `ubuntu-latest` | Ubuntu 26.04.1, 4 vCPU | CI와 같은 종류의 실행 환경 |
| Docker Engine | 29.4.2 | 컨테이너 실행과 healthcheck |
| MySQL 공식 이미지 `mysql:8.4` | 8.4.13 | `mysqladmin`으로 준비 확인, `mysql`로 로그인 확인 |
| [measure-db-health.sh](../../scripts/measure-db-health.sh) | 이 저장소 | 반복 실행과 CSV 기록 |

## 측정 방법

1. 매번 빈 볼륨으로 MySQL을 시작한다. 환경 변수, 실행 옵션, 확인 주기는 `compose.yaml`과 같다.
2. 0.1초마다 상태를 보다가 `healthy`가 되면 바로 앱 계정(`naisa`)으로 컨테이너 주소에 로그인해 `SELECT 1`을 실행한다.
3. 두 방식을 번갈아 20번씩 실행하고, 이 과정을 두 번 했다.

```bash
bash scripts/measure-db-health.sh 20
```

- 원자료: [24-db-healthcheck.csv](24-db-healthcheck.csv)
- 실행 기록: [1차](https://github.com/Naisa-space/naisa/actions/runs/48579069902), [2차](https://github.com/Naisa-space/naisa/actions/runs/48581463907)

## 한계

- 1차의 시간 값은 참고용이다. 시스템 시각으로 쟀는데 40행 중 3행에서 나중 시각이 더 작게 나왔다. 2차부터 부팅 뒤 경과 시간으로 바꿨다. 로그인 성공 여부는 시각과 관계없다.
- MySQL만 따로 띄운 측정이다. PR #14와 #23에서 backend가 종료된 당시 로그는 남아 있지 않아, 그 실패가 이 문제 때문이었다고 직접 확인하지는 못했다. #23에서 DB가 시작 약 5.5초 뒤 `healthy`가 되고 backend가 곧 종료된 흐름은 1차 결과와 맞는다.
- 외부 저장소 오류로 생기는 실패는 막지 못한다. PR #25의 첫 CI는 Maven Central의 429 응답 때문에 이미지 빌드에서 실패했다.
