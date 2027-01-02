#!/usr/bin/env bash
set -euo pipefail

source_file=$(dirname -- "$0")/../deploy/Caddyfile
root=/etc/caddy
site=$root/myweb/Caddyfile
if [[ ! -d $root/myweb ]]; then
  echo "Caddy deployment skipped (see docs/deployment.md for initial setup)." >&2
  exit 0
fi
grep -Fxq 'import myweb/Caddyfile' "$root/Caddyfile" || {
  echo "Missing import myweb/Caddyfile in $root/Caddyfile" >&2
  exit 1
}
[[ -f $site && ! -L $site ]] || { echo "Missing initial site file" >&2; exit 1; }
exec 9>"$root/myweb/.lock"
flock -x 9
if cmp -s "$source_file" "$site"; then
  echo "Caddy configuration unchanged."
  exit 0
fi

work=$(mktemp -d "$root/myweb/.deploy.XXXXXXXX")
rollback=false
cleanup() {
  if $rollback; then
    mv -fT "$work/previous" "$site"
    echo "Restored previous Caddyfile." >&2
    sudo -n /usr/bin/systemctl reload caddy || echo "Check caddy.service immediately." >&2
  fi
  rm -rf -- "$work"
}
trap cleanup EXIT
trap 'exit 1' INT TERM HUP
install -m 0644 "$source_file" "$work/Caddyfile"
caddy validate --config "$work/Caddyfile"
cp -p "$site" "$work/previous"
rollback=true
mv -fT "$work/Caddyfile" "$site"
caddy validate --config "$root/Caddyfile"
sudo -n /usr/bin/systemctl reload caddy
rollback=false
echo "Caddy configuration deployed."
