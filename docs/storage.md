# Silo 파일 저장소

MinIO 서버와 초기화 이미지 대신 MinIO 기반 유지보수 포크인
[PGSTY Silo](https://github.com/pgsty/silo)를 사용합니다.
공식 이미지 `pgsty/silo:RELEASE.2026-12-07T07-00-00Z`로 버전을 고정했으며,
서버와 같은 이미지에 포함된 `mcli`로 `mywebbucket`을 초기화합니다.
별도의 `minio/minio`, `minio/mc` 이미지나 Go 소스 빌드는 필요하지 않습니다.

## 기존 설정과의 호환성

- Compose 서비스 이름 `minio`, 기존 `minio-data` 볼륨, S3 API 포트 `9000`,
  콘솔 포트 `9001`을 유지합니다. 기본 Compose의 호스트 포트도 `19000`/`19001`입니다.
- 서버의 `MINIO_*` 환경 변수와 `/minio/health/live` 경로를 그대로 사용합니다.
- 백엔드는 S3 호환 MinIO Java SDK와 `storage.provider=minio` 어댑터를 유지합니다.
  Java SDK를 교체하거나 게시판 API를 수정할 필요는 없습니다.
- 공개 파일 경로와 `mywebbucket`의 익명 다운로드 정책은 유지합니다.
  익명 업로드는 허용하지 않습니다.

## 개발 환경 실행

프로젝트 루트의 기존 환경 파일을 그대로 사용합니다.

```powershell
docker compose up -d --build
docker compose logs minio minio-init
```

기존 루트 운영 Compose는 `docker compose -f docker-compose.prod.yml up -d --build`를
사용합니다. `minio-init`이 종료 코드 0으로 끝나고 버킷·다운로드 정책 설정 완료
로그가 나오면 정상입니다. 반복 실행해도 이미 있는 버킷을 다시 사용합니다.

## 기존 설치 전환

Silo는 기존 `.minio.sys` 메타데이터와 저장 형식을 유지하지만, 버전 간 변경을
포함하는 저장소 업그레이드입니다. [공식 호환성 안내](https://silo.pgsty.com/compatibility/server/)와
[릴리스 안내](https://silo.pgsty.com/release/silo/20261207/)를 확인하세요.

1. 업로드 등 쓰기를 중지하고 기존 저장소의 버전·이미지 ID를 기록합니다.
   저장소를 정지한 상태에서 데이터 볼륨과 서버 환경 파일을 별도 위치에 백업합니다.
2. 기존 설치와 같은 Compose 파일·프로젝트 이름·환경 파일을 사용합니다.
   서비스 이름과 볼륨 이름을 변경하거나 `docker compose down -v`를 실행하지 않습니다.
3. 루트 Compose는 `docker compose up -d minio minio-init`로 저장소를 전환합니다.
   서버 배포 구성은 아래 명령으로 기반 서비스를 갱신합니다.

   ```bash
   DEPLOY_ENV_FILE=/etc/myweb/.env.prod COMPOSE_PROJECT_NAME=myweb bash scripts/bootstrap.sh
   ```

   `bootstrap.sh`는 공식 Silo 기반 이미지를 빌드하고 기존 데이터 볼륨을 연결합니다.
   기존 서버 배포의 UID/GID `65532:65532`를 유지하고, 새 볼륨도 같은 계정이
   쓸 수 있도록 이미지의 `/data` 소유권을 준비합니다.
4. 콘솔 로그인, 기존 첨부파일 다운로드, 새 파일 업로드를 확인한 뒤 쓰기를 재개합니다.
   서버 배포의 앱 반영은 기존 `scripts/deploy.sh` 절차를 따릅니다.

자동 앱 배포는 기반 저장소를 교체하지 않으므로, 기존 서버에서는 PR 반영 후
`bootstrap.sh`를 별도로 실행해야 Silo로 전환됩니다. 새 이미지 다운로드가 실패하면
`bootstrap.sh`는 기반 서비스를 교체하기 전에 중단됩니다.

되돌릴 때는 Silo와 앱 쓰기를 중지하고 기존 이미지와 전환 전 볼륨 백업을 함께
복구합니다. 업그레이드 후 변경된 데이터에 이전 바이너리만 연결하는 방식은 피합니다.
