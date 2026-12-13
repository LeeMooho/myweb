#!/usr/bin/env bash
set -euo pipefail
source "$(dirname -- "${BASH_SOURCE[0]}")/compose-common.sh"
# One-time infrastructure setup; repeated runs reuse the same named volumes.
"${compose[@]}" build --pull minio
"${compose[@]}" up -d --wait --wait-timeout 180 db minio cloudbeaver
# Current application renders public attachment URLs; never allow anonymous writes.
"${compose[@]}" exec -T minio sh -eu <<'SILO_INIT'
mcli_config=$(mktemp -d)
trap 'rm -rf "$mcli_config"' EXIT
mcli --config-dir "$mcli_config" alias set local http://127.0.0.1:9000 "$MINIO_ROOT_USER" "$MINIO_ROOT_PASSWORD" >/dev/null
mcli --config-dir "$mcli_config" mb --ignore-existing local/mywebbucket >/dev/null
mcli --config-dir "$mcli_config" anonymous set download local/mywebbucket >/dev/null
SILO_INIT
echo "DB, Silo and CloudBeaver are ready; mywebbucket permits anonymous reads, not writes."
