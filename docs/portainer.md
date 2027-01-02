# Portainer CE로 Docker 관리

[독립 Compose 구성](../ops/portainer/compose.yaml)으로 Docker 호스트마다 Portainer CE 2.45.6 LTS를 한 번만 실행합니다. 같은 엔진에 있는 기존 앱, Demo, DB, Silo와 모니터링 컨테이너를 한 화면에서 확인할 수 있습니다. 앱의 시작과 종료, 자동 배포는 Portainer를 재시작하지 않습니다.

**관리자 권한에 주의하세요.** Docker 소켓에 접근하면 호스트 전체를 관리할 수 있습니다. 신뢰하는 관리자만 접속할 수 있도록 하고 웹 프록시나 인터넷에 관리 포트를 공개하지 마세요. 이 구성은 Linux 컨테이너와 `/var/run/docker.sock`을 사용하는 로컬 Docker 엔진을 전제로 합니다.

## 실행 및 초기 설정

저장소 루트에서 실행합니다. 원격 서버에서는 먼저 개인 PC에서 아래 SSH 터널을 열어 둡니다. 계정과 서버 주소는 실제 값으로 바꿉니다.

```bash
ssh -N -L 127.0.0.1:9443:127.0.0.1:9443 deploy@server.example.com
```

Docker 호스트에서 다음 명령을 실행합니다.

```bash
docker compose -f ops/portainer/compose.yaml up -d
docker compose -f ops/portainer/compose.yaml ps
```

1. 개인 PC에서 [https://127.0.0.1:9443](https://127.0.0.1:9443)을 엽니다. 기본 자체 서명 인증서로 인해 경고가 표시될 수 있습니다. 접속 주소와 터널 대상을 확인합니다.
2. 최초 실행 후 5분 안에 전용 관리자 계정과 강력한 비밀번호를 설정합니다. 공용 호스트에서는 초기 설정 중 다른 로컬 사용자가 접근하지 않도록 주의합니다. 초기 설정 시간이 지나면 아래 restart 명령으로 다시 시작합니다.
3. **Home**에서 로컬 Docker 환경(`primary`)을 열고 **Containers**에서 상태와 로그를 확인합니다. **Volumes**에서 앱별 데이터 볼륨을 확인할 수 있습니다. 이미 Compose로 배포한 서비스를 Portainer에서 중복 생성하지 않습니다. 영구적인 설정 변경은 저장소에 반영합니다.

HTTPS 관리 포트만 호스트의 루프백에 게시합니다. HTTP 관리와 외부 에이전트 포트는 게시하지 않습니다. 포트 충돌 시 `ops/portainer/.env`에 `PORTAINER_PORT=19443`을 설정하고 터널과 접속 주소도 변경합니다. 별도 프로젝트 이름 `myweb-portainer`를 유지하도록 앱용 `COMPOSE_PROJECT_NAME`을 설정하지 않은 셸에서 실행합니다.

## 유지보수

```bash
docker compose -f ops/portainer/compose.yaml logs --tail 100 portainer
docker compose -f ops/portainer/compose.yaml restart portainer
```

종료할 때는 `docker compose -f ops/portainer/compose.yaml down`을 사용합니다. 계정과 환경 설정은 `myweb-portainer_data` 볼륨의 `/data`에 유지됩니다. 볼륨을 삭제하는 `down -v`는 피하세요. 버전을 변경하기 전 Portainer 설정을 백업합니다. Portainer 설정 백업에는 MySQL과 Silo의 실제 데이터가 포함되지 않습니다.

[Portainer 공식 설치 안내](https://docs.portainer.io/start/install-ce/server/docker/linux) · [릴리스 정보](https://github.com/portainer/portainer/releases/tag/2.45.6)
