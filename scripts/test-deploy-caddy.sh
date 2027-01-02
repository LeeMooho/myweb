#!/usr/bin/env bash
set -euo pipefail
tmp=$(mktemp -d)
trap 'rm -rf -- "$tmp"' EXIT
mkdir -p "$tmp"/{scripts,deploy,myweb}
sed "s|^root=/etc/caddy$|root=$tmp|" scripts/deploy-caddy.sh > "$tmp/scripts/run"
cp deploy/Caddyfile "$tmp/deploy/"
echo 'import myweb/Caddyfile' > "$tmp/Caddyfile"
echo 'localhost:9000' > "$tmp/old"
cp "$tmp/old" "$tmp/myweb/Caddyfile"
cat > "$tmp/sudo" <<'SH'
#!/bin/bash
[[ "$*" == '-n /usr/bin/systemctl reload caddy' ]] || exit 2
echo reload >> "$tmp/log"
[[ ! -f $tmp/fail ]] || cmp -s "$tmp/old" "$tmp/myweb/Caddyfile"
SH
chmod +x "$tmp/sudo"
export tmp PATH="$tmp:$PATH"
touch "$tmp/fail"
if bash "$tmp/scripts/run"; then exit 1; fi
cmp "$tmp/old" "$tmp/myweb/Caddyfile"
[[ $(wc -l < "$tmp/log") == 2 ]]
rm "$tmp/fail"
bash "$tmp/scripts/run"
cmp deploy/Caddyfile "$tmp/myweb/Caddyfile"
bash "$tmp/scripts/run"
[[ $(wc -l < "$tmp/log") == 3 ]]
echo 'invalid {' > "$tmp/deploy/Caddyfile"
if bash "$tmp/scripts/run"; then exit 1; fi
cmp deploy/Caddyfile "$tmp/myweb/Caddyfile"
