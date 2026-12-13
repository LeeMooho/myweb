# CloudBeaver 웹 DB 관리

[CloudBeaver](https://github.com/dbeaver/cloudbeaver)는 브라우저에서 사용하는
DBeaver의 웹 DB 관리 도구입니다. 세 Compose 구성에
`dbeaver/cloudbeaver:26.3.0`을 추가했습니다.

## 로컬 실행

```powershell
docker compose up -d cloudbeaver
```

DB도 의존 서비스로 시작합니다. 브라우저에서 `http://localhost:8978`에 접속하고
최초 설정 마법사에서 관리자 계정을 만듭니다. 이 관리자 계정은 MySQL 계정과
별개입니다. MySQL 연결을 추가할 때 다음 값을 사용합니다.

| 설정 | 값 |
| --- | --- |
| 호스트 | `db` |
| 포트 | `3306` |
| 데이터베이스 | 환경 파일의 `DB_NAME` |
| 계정 / 비밀번호 | 환경 파일의 `DB_USER` / `DB_PASS` |

루트 Compose에서 DB를 root 계정으로 초기화했다면 해당 DB 계정을 사용합니다.
연결은 컨테이너 내부에서 이루어지므로 `localhost`나 호스트 포트 `3307`을
입력하지 않습니다. 초기화된 DB의 계정을 변경할 때는 환경 파일뿐 아니라
DB 내부 계정도 함께 변경합니다.

## 서버 배포

`scripts/bootstrap.sh`가 DB·Silo와 함께 CloudBeaver를 시작합니다.
이미 기반 서비스를 준비한 서버에서는 다음 명령으로 추가할 수도 있습니다.

```bash
docker compose --env-file /etc/myweb/.env.prod -p myweb -f deploy/compose.yml up -d cloudbeaver
```

개인 PC에서 터널을 연 뒤 `http://localhost:8978`에 접속합니다.

```bash
ssh -L 8978:127.0.0.1:8978 <SSH계정>@<서버주소>
```

포트는 호스트의 `127.0.0.1`에만 공개합니다. `CLOUDBEAVER_PORT`로 호스트 포트를
변경할 수 있으며, 변경한 경우 터널의 서버 포트도 맞춥니다.
서버 배포에서 DB 접속에는 앱 전용 `DB_USER` / `DB_PASS`를 사용합니다.

관리자 설정과 저장한 연결 정보는 `cloudbeaver-workspace` 볼륨에 유지됩니다.
기존 Compose 프로젝트 이름을 유지하고 이 볼륨을 백업 대상에 포함하세요.
컨테이너 재생성이나 앱 배포는 이 볼륨을 삭제하지 않습니다.
