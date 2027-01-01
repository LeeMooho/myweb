# Myweb Demo

저장소 루트의 기존 앱과 별도로 실행한다. Compose 프로젝트 이름은 `myweb-demo`이며 DB와 MinIO 볼륨을 새로 만든다. 기존 운영 DB나 이전 ZIP의 볼륨을 연결하지 않는다. 새 스키마를 기준으로 Flyway V1과 V2를 정의했다.

## 로컬 실행

Docker Compose v2에서 저장소 루트 기준으로 실행한다. 포트 변경이 필요하면 먼저 `demo/.env.example`을 `demo/.env`로 복사해 수정한다. 기존 개발 서버가 3000을 사용한다면 GRAFANA_PORT를 3001로 변경한다.

```bash
cd demo
docker compose up -d --build --wait
docker compose --profile test run --rm demo-test
docker compose --profile test run --rm monitoring-test
```

- 웹은 http://127.0.0.1:8088, Mailpit은 http://127.0.0.1:8025 에서 확인한다. 메일은 로컬 테스트용이다.
- Grafana는 http://127.0.0.1:3000, Prometheus는 http://127.0.0.1:9090 에서 확인한다. Grafana 계정은 .env.example의 GRAFANA_USER와 GRAFANA_PASSWORD를 참고한다.
- 기본 데모 계정은 `demo`, `demo_writer`, `demo_reader`이며 공통 비밀번호는 `DemoPass123!`이다. 세 계정의 권한은 같고 각자 자신의 글만 수정할 수 있다. 공개 서버에서 기본 계정이나 비밀번호를 사용하지 않는다.
- 최초 실행 시 각 계정에 글 2개와 글당 사진 1개를 생성한다. [사진 출처](DEMO_IMAGE_CREDITS.md). 초기 상태에서 demo-test를 실행한 뒤 글을 수정해 본다.
- 초기화 완료 후 재시작해도 수정·삭제한 글과 변경한 비밀번호를 유지한다. DEMO_ENABLED=false는 시드 실행만 막는다. 기존 계정은 유지된다.
- 종료 시 `docker compose down`으로 볼륨을 보존한다.

## 데이터 사전

| 테이블 | 주요 컬럼 | 의미 |
| --- | --- | --- |
| users | id, username, display_name, last_login_at | UUID 회원 번호, 로그인 ID, 표시명, 최근 로그인 |
| posts | author_id, title, content, version, views | 회원 참조, 제목, 본문, 동시 수정 충돌 확인용 버전, 조회수 |
| attachments | uploader_id, post_id, object_key, state | 업로더, 연결된 글, MinIO 키, 업로드 및 연결 상태 |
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
