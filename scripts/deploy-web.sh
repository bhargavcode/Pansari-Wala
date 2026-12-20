#!/usr/bin/env bash
# Upload webApp JS dist to EC2 and reload nginx.
# Required env: EC2_HOST, EC2_USER, EC2_SSH_KEY_PATH
# Optional: EC2_WEB_ROOT (default /var/www/jansho)
set -euo pipefail

: "${EC2_HOST:?EC2_HOST is required}"
: "${EC2_USER:?EC2_USER is required}"
: "${EC2_SSH_KEY_PATH:?EC2_SSH_KEY_PATH is required}"
EC2_WEB_ROOT="${EC2_WEB_ROOT:-/var/www/jansho}"

DIST_DIR="${DIST_DIR:-webApp/build/dist/js/productionExecutable}"
KNOWN_HOSTS="${RUNNER_TEMP:-/tmp}/ec2_known_hosts"
SSH_OPTS=(
  -i "$EC2_SSH_KEY_PATH"
  -o StrictHostKeyChecking=accept-new
  -o UserKnownHostsFile="$KNOWN_HOSTS"
  -o IdentitiesOnly=yes
  -o ConnectTimeout=20
)

if [[ ! -d "$DIST_DIR" ]]; then
  echo "Web dist not found: $DIST_DIR" >&2
  exit 1
fi

if [[ ! -f "$DIST_DIR/index.html" ]]; then
  found="$(find "$DIST_DIR" -name index.html -print -quit 2>/dev/null || true)"
  if [[ -n "${found}" ]]; then
    DIST_DIR="$(dirname "$found")"
    echo "Using nested dist: $DIST_DIR"
  else
    echo "index.html not found under $DIST_DIR" >&2
    exit 1
  fi
fi

# Bust browser caches per deploy: webApp.js has no content hash in its filename.
BUILD_STAMP="${GITHUB_SHA:-$(date +%s)}"
BUILD_STAMP="${BUILD_STAMP:0:12}"
sed -i.bak -E "s#src=\"webApp\.js(\?v=[^\"]*)?\"#src=\"webApp.js?v=${BUILD_STAMP}\"#" "$DIST_DIR/index.html"
sed -i.bak -E "s#href=\"styles\.css(\?v=[^\"]*)?\"#href=\"styles.css?v=${BUILD_STAMP}\"#" "$DIST_DIR/index.html"
rm -f "$DIST_DIR/index.html.bak"

echo "Trusting host key for ${EC2_HOST}"
: > "$KNOWN_HOSTS"
ssh-keyscan -T 20 -H "$EC2_HOST" >> "$KNOWN_HOSTS" 2>/dev/null || true
if ! ssh "${SSH_OPTS[@]}" -o BatchMode=yes "${EC2_USER}@${EC2_HOST}" "true"; then
  echo "Cannot SSH to ${EC2_HOST}:22 from GitHub Actions." >&2
  echo "Use the matching environment SSH key, and allow inbound TCP 22 from GitHub runner IPs." >&2
  exit 255
fi

REMOTE_TMP="/tmp/jansho-web-$$"
echo "Uploading $DIST_DIR -> ${EC2_USER}@${EC2_HOST}:${REMOTE_TMP} (root ${EC2_WEB_ROOT})"
ssh "${SSH_OPTS[@]}" "${EC2_USER}@${EC2_HOST}" "rm -rf '${REMOTE_TMP}' && mkdir -p '${REMOTE_TMP}'"
scp -r "${SSH_OPTS[@]}" "${DIST_DIR}/." "${EC2_USER}@${EC2_HOST}:${REMOTE_TMP}/"

ssh "${SSH_OPTS[@]}" "${EC2_USER}@${EC2_HOST}" bash -s <<EOF
set -euo pipefail
mkdir -p '${EC2_WEB_ROOT}'
if command -v rsync >/dev/null 2>&1; then
  rsync -a --delete '${REMOTE_TMP}/' '${EC2_WEB_ROOT}/'
else
  rm -rf '${EC2_WEB_ROOT:?}'/*
  cp -a '${REMOTE_TMP}/.' '${EC2_WEB_ROOT}/'
fi
rm -rf '${REMOTE_TMP}'
NGINX_BIN="\$(command -v nginx || true)"
if [[ -z "\$NGINX_BIN" && -x /usr/sbin/nginx ]]; then
  NGINX_BIN=/usr/sbin/nginx
fi
if [[ -n "\$NGINX_BIN" ]]; then
  # The app sends X-App-Language on every API call; nginx owns CORS, so its preflight must allow it.
  for NGINX_CONF in /etc/nginx/conf.d/jansho-dev.conf /etc/nginx/conf.d/jansho.conf; do
    [[ -f "\$NGINX_CONF" ]] || continue
    if ! grep -q 'X-App-Language' "\$NGINX_CONF"; then
      sudo cp "\$NGINX_CONF" /tmp/jansho.conf.bak
      sudo sed -i 's/Access-Control-Allow-Headers "Authorization, Content-Type, Accept"/Access-Control-Allow-Headers "Authorization, Content-Type, Accept, X-App-Language"/g' "\$NGINX_CONF"
      if ! sudo "\$NGINX_BIN" -t; then
        echo "nginx CORS patch failed validation; restoring previous config" >&2
        sudo cp /tmp/jansho.conf.bak "\$NGINX_CONF"
      fi
    fi
    # Dev serves the website and API on one host. A /master prefix was returning index.html for catalog APIs.
    if grep -q 'location \^~ /master' "\$NGINX_CONF"; then
      sudo cp "\$NGINX_CONF" /tmp/jansho.conf.bak
      sudo python3 - "\$NGINX_CONF" <<'PY'
import pathlib, sys
path = pathlib.Path(sys.argv[1])
text = path.read_text()
old = """    location ^~ /master {
        try_files /index.html =404;
    }"""
new = """    location = /master {
        try_files /index.html =404;
    }

    location = /master/ {
        try_files /index.html =404;
    }"""
if old not in text:
    raise SystemExit("master location block not found")
path.write_text(text.replace(old, new))
PY
      if ! sudo "\$NGINX_BIN" -t; then
        echo "nginx master-route patch failed validation; restoring previous config" >&2
        sudo cp /tmp/jansho.conf.bak "\$NGINX_CONF"
      fi
    fi
    # Shared dev host: missing .jpg/.png API paths must fall through to Ktor, not nginx 404.
    if grep -q 'try_files \$uri =404;' "\$NGINX_CONF" && grep -q 'jpe\\?g' "\$NGINX_CONF"; then
      sudo cp "\$NGINX_CONF" /tmp/jansho.conf.bak
      sudo python3 - "\$NGINX_CONF" <<'PY'
import pathlib, sys
path = pathlib.Path(sys.argv[1])
text = path.read_text()
old = """    location ~* \\.(js|mjs|css|wasm|png|jpe?g|webp|svg|ico|woff2?|ttf|otf|json|map|cvr)$ {
        try_files \$uri =404;
    }"""
new = """    location ~* \\.(js|mjs|css|wasm|png|jpe?g|webp|svg|ico|woff2?|ttf|otf|json|map|cvr)$ {
        try_files \$uri @jansho_dev_api;
    }

    location @jansho_dev_api {
        proxy_pass http://jansho_dev_api;
        proxy_http_version 1.1;
        proxy_set_header Host \$host;
        proxy_set_header X-Real-IP \$remote_addr;
        proxy_set_header X-Forwarded-For \$proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto \$scheme;
        proxy_read_timeout 120s;
    }"""
if old in text and "location @jansho_dev_api" not in text:
    path.write_text(text.replace(old, new))
PY
      if ! sudo "\$NGINX_BIN" -t; then
        echo "nginx image-route patch failed validation; restoring previous config" >&2
        sudo cp /tmp/jansho.conf.bak "\$NGINX_CONF"
      fi
    fi
  done
  sudo "\$NGINX_BIN" -t
  sudo systemctl reload nginx
else
  echo "nginx not found — files copied to ${EC2_WEB_ROOT}"
fi
EOF

echo "Web deploy complete."
