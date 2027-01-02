# Myweb Demo

호스트의 컨테이너 상태와 로그는 [Portainer CE](../docs/portainer.md)에서 확인할 수 있다. 기존 앱과 같은 Docker 엔진을 사용하면 한 번만 설치한다.

저장소 루트의 기존 앱과 별도로 실행한다. Compose 프로젝트 이름은 `myweb-demo`이며 DB와 오브젝트 스토리지 볼륨을 새로 만든다. 기존 운영 DB나 이전 ZIP의 볼륨을 연결하지 않는다. 새 스키마를 기준으로 Flyway V1과 V2를 정의했다.

## 기존 배포와 Demo의 차이

| 구분 | 기존 서버 배포 | 이 Demo |
| --- | --- | --- |
| 실행 설정 | [deploy/compose.yml](../deploy/compose.yml) | [demo/compose.yaml](compose.yaml) |
| 웹 요청 | 운영 도메인 사용 시 호스트 Caddy가 HTTPS를 종료하고 127.0.0.1:8088의 Nginx로 전달 | 127.0.0.1:8089의 Caddy가 정적 파일과 API 프록시를 담당 |
| API와 첨부 | /api 및 /storage/mywebbucket/ | /api/v1 및 권한을 확인하는 첨부 API |
| 웹 지표 | [운영 배포 예시](../docs/deployment.md)에는 수집 설정 없음 | Prometheus가 Caddy 내장 지표를 직접 수집 |

Demo는 독립적인 로컬 HTTP 환경이다. 운영 호스트의 Caddyfile, 인증서, 배포 스크립트는 그대로 유지한다. Demo 지표에는 운영 도메인의 HTTPS 연결이나 기존 Nginx 요청이 포함되지 않는다.

```mermaid
flowchart LR
    Browser[브라우저] -->|127.0.0.1:8089| Web[Caddy / React]
    Web -->|/api/*| API[Spring Boot]
    API --> DB[(MySQL)]
    API --> Store[(PGSTY Silo)]
    API --> Mail[Mailpit]
    Grafana -->|PromQL| Prometheus
    Prometheus -->|web:9180/metrics| Web
    Prometheus -->|api:8081/actuator/prometheus| API
```

## 로컬 실행

Docker Compose v2에서 실행한다. 로컬 포트를 바꾸려면 먼저 [환경변수 예시](.env.example)를 `demo/.env`로 복사해 수정한다. 기존 .env가 있으면 WEB_PORT와 GRAFANA_PORT가 아래 기본값보다 우선한다. 기존 서버의 8088과 개발 React의 3000을 피하려면 각각 8089와 3001을 사용한다.

### 첨부파일 저장소

[PR #9](https://github.com/LeeMooho/myweb/pull/9)와 같은 `pgsty/silo:RELEASE.2026-12-07T07-00-00Z`를 기본 이미지로 사용한다. 새 설치에서는 STORAGE_IMAGE를 지정할 필요가 없다. 기존 .env나 셸에서 이 변수를 지정했다면 해당 값이 우선하므로 실행 전 `docker compose config --images`로 확인한다.

- API는 Silo의 준비 상태 확인이 성공한 뒤 기동한다. 내부 주소 `http://storage:9000`, 버킷 `myweb`, 볼륨 `objects:/data`는 유지한다.
- Silo가 지원하는 `MINIO_ROOT_USER`, `MINIO_ROOT_PASSWORD`, `/minio/health/ready`와 S3 호환 MinIO Java SDK를 계속 사용한다. MinIO 서버 이미지를 별도로 받지 않는다.
- 이전 MinIO 볼륨을 사용하는 경우 전환 전에 쓰기를 중지하고 DB와 객체를 함께 백업한다. 복사본으로 기존 첨부파일 다운로드와 신규 업로드를 확인한 뒤 전환한다. 원본과 분리해 처음부터 실습하려면 아래 명령 전에 `export COMPOSE_PROJECT_NAME=myweb-silo-demo`로 새 프로젝트 이름을 지정한다. 기존 환경을 동시에 실행할 경우 호스트 포트도 변경한다.

### 실행과 확인

```bash
cd demo
docker compose up -d --build --wait
docker compose --profile test run --rm demo-test
docker compose --profile test run --rm monitoring-test
```

이전 Demo가 실행 중이었다면 새 구성이 정상인지 확인한 뒤 `docker compose up -d --remove-orphans`로 이 프로젝트의 남은 이전 컨테이너를 정리할 수 있다. 실행 전에 프로젝트 이름과 정리 대상을 확인한다.

| 접속 대상 | 로컬 주소 | 컨테이너 내부 |
| --- | --- | --- |
| 웹 | http://127.0.0.1:8089 | web:80 |
| Grafana | http://127.0.0.1:3001 | grafana:3000 |
| Prometheus | http://127.0.0.1:9090 | prometheus:9090 |
| 테스트 메일 | http://127.0.0.1:8025 | mail:8025 |

- Grafana 계정은 .env.example의 GRAFANA_USER와 GRAFANA_PASSWORD를 참고한다.
- 기본 데모 계정은 `demo`, `demo_writer`, `demo_reader`이며 공통 비밀번호는 `DemoPass123!`이다. 세 계정의 권한은 같고 각자 자신의 글만 수정할 수 있다. 공개 서버에서 기본 계정이나 비밀번호를 사용하지 않는다.
- 최초 실행 시 각 계정에 글 2개와 글당 사진 1개를 생성한다. [사진 출처](DEMO_IMAGE_CREDITS.md). 초기 상태에서 demo-test를 실행한 뒤 글을 수정해 본다.
- 초기화 완료 후 재시작해도 수정·삭제한 글과 변경한 비밀번호를 유지한다. DEMO_ENABLED=false는 시드 실행만 막는다. 기존 계정은 유지된다.
- 종료 시 `docker compose down`으로 볼륨을 보존한다.

## Caddy 모니터링

[Caddyfile](frontend/Caddyfile)에서 내장 메트릭을 활성화하고 관리 API는 끈다. [Prometheus](monitoring/prometheus/prometheus.yml)는 15초마다 웹과 Spring Boot의 별도 내부 포트 및 자기 자신의 지표를 읽는다. Caddy에는 별도 Exporter가 필요 없다. 내부 네트워크의 다른 컨테이너도 이 포트에 접근할 수 있으므로 신뢰하는 서비스만 연결한다.

1. [Targets](http://127.0.0.1:9090/targets)에서 `caddy`, `api`, `prometheus`가 모두 UP인지 확인한다. 웹 주소로 `/metrics`와 `/actuator/prometheus`에 접근하면 404가 정상이다.
2. 웹에서 게시글을 조회하고 두 차례 이상 수집한 뒤 Grafana의 **Myweb Overview**를 연다. 웹 패널은 처리 중인 요청 수와 초당 요청 수를 보여준다. 처리 중 요청 수는 유휴 TCP 연결을 포함하지 않는다. 초당 요청 수에는 웹 상태 확인도 포함된다.
3. 웹 요청 하나가 여러 Caddy 핸들러에 기록되므로 `server="web",handler="subroute"`에 한정해 계산한다. 내부 수집 요청도 제외된다. Caddy 버전이나 라우팅 변경 후에는 monitoring-test로 두 패널의 값이 실제로 수집되는지 확인한다.
4. [CaddyDown](monitoring/prometheus/alerts.yml)은 수집 실패 또는 대상 누락이 1분간 이어지면 발동한다. 이는 지표 수집 상태를 알려준다. 실제 서비스 장애를 확인할 때는 웹의 `/healthz`와 API의 `/api/v1/health`도 각각 조회한다. 외부 알림 발송은 별도 설정이 필요하다.

### 프록시와 인증

Caddy는 기본 설정에서 클라이언트가 보낸 X-Forwarded-For를 신뢰하지 않고 접속 주소를 전달한다. Compose 내부에서만 접근하는 Tomcat은 native 전달 헤더 처리를 통해 인증 요청의 주소를 구분한다. API 포트를 호스트에 직접 공개하지 않는다. 별도의 프록시를 앞에 추가하면 신뢰할 프록시 주소와 원본 클라이언트 IP 처리부터 검토한다. 기존 Nginx의 요청 제한 지시어는 사용하지 않으며 Spring의 로그인·가입·ID 확인 제한은 주소당 분당 30회다.

## 데이터 사전

| 테이블 | 주요 컬럼 | 의미 |
| --- | --- | --- |
| users | id, username, display_name, last_login_at | UUID 회원 번호, 로그인 ID, 표시명, 최근 로그인 |
| posts | author_id, title, content, version, views | 회원 참조, 제목, 본문, 동시 수정 충돌 확인용 버전, 조회수 |
| attachments | uploader_id, post_id, object_key, state | 업로더, 연결된 글, Silo 객체 키, 업로드 및 연결 상태 |
| jobs | kind, payload, attempts, next_attempt_at | 메일 발송 및 객체 삭제 작업, 처리 대상, 시도 횟수, 다음 실행 시각 |
| demo_seed_runs | seed_key, completed | 시드 버전별 중복 실행 방지 |

[업무 스키마](backend/api/src/main/resources/db/migration/V1__initial.sql)와 [초기화 기록](backend/api/src/main/resources/db/migration/V2__demo_seed.sql)에 공통으로 적용한 감사 컬럼은 다음과 같다.

| 최초 등록 | 최종 변경 | 값 |
| --- | --- | --- |
| FSR_DTM | LST_DTM | DB 처리 시각 TIMESTAMP(6) |
| FSR_USER_NO | LST_USER_NO | 회원 UUID 또는 자동 작업의 SYSTEM |
| FSR_MODULE_NM | LST_MODULE_NM | identity.signup, board.edit, attachments.link 등 서버의 처리 기능 |

데모 글의 author_id는 실제 편집 권한이 있는 계정이다. 최초 등록 주체는 SYSTEM이며 모듈은 demo.seed다. 화면용 created_at은 샘플의 게시 시점을 표현하므로 실제 초기화 시각인 FSR_DTM과 다를 수 있다. 등록 후 회원 로그인, 본문 편집, 파일 상태 전환 및 작업 재시도에서는 최종 변경 정보만 갱신한다. 조회수 증가는 편집으로 집계하지 않는다. 이 여섯 컬럼에는 중간 변경 내역과 삭제된 행의 이력이 남지 않는다.

### 변경 확인

demo로 로그인해 본인 글을 수정한 뒤 아래 쿼리로 최초 등록자와 최종 편집자를 비교한다.

```sql
SELECT p.title, a.username AS author, p.FSR_DTM, p.FSR_USER_NO, p.FSR_MODULE_NM,
       p.LST_DTM, COALESCE(e.username, p.LST_USER_NO) AS last_editor, p.LST_MODULE_NM
FROM posts p
JOIN users a ON a.id = p.author_id
LEFT JOIN users e ON e.id = p.LST_USER_NO
ORDER BY p.LST_DTM DESC;
```

## 개별 검증

demo 디렉터리에서 JDK 25와 Node 24를 사용한다.

```bash
(cd backend && ./gradlew check :api:bootJar)
(cd frontend && npm ci && npm test && npm run build)
docker compose --profile test config --quiet
```
