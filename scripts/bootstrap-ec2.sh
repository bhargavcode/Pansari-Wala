#!/usr/bin/env bash
# One-time EC2 bootstrap (run on the instance as a sudo-capable user).
# Prod and dev are separate instances. Each API listens on port 8080.
# Usage:
#   sudo bash scripts/bootstrap-ec2.sh prod [deploy_user]
#   sudo bash scripts/bootstrap-ec2.sh dev  [deploy_user]
set -euo pipefail

if [[ "$(uname -s)" != "Linux" ]]; then
  echo "Run this on the EC2 instance, not on $(uname -s)." >&2
  echo "Prod: ssh -i YOUR_KEY.pem ec2-user@13.205.224.12" >&2
  echo "Dev:  ssh -i YOUR_KEY.pem ec2-user@13.206.33.247" >&2
  exit 1
fi

MODE="${APP_ENV:-}"
if [[ "${1:-}" == "dev" || "${1:-}" == "prod" ]]; then
  MODE="$1"
  shift
fi
MODE="${MODE:-prod}"
DEPLOY_USER="${1:-${SUDO_USER:-ec2-user}}"

if [[ "$MODE" == "dev" ]]; then
  DEPLOY_PATH="${DEPLOY_PATH:-/opt/jansho-dev}"
  SERVICE_NAME="${SERVICE_NAME:-jansho-dev-server}"
  PORT="${PORT:-8080}"
  APP_ENV_VALUE=dev
  AUTH_DEV_MODE=false
  PUBLIC_URL="https://dev.api.jansho.com"
  CASHFREE_ENV_VALUE=sandbox
  FIREBASE_PROJECT="jansho-dev"
  FIREBASE_API_KEY_VALUE="AIzaSyAl57ptCoK3uqJd-mPfulwdoa_cHQIo0ZE"
  S3_BUCKET_VALUE="pansariwala-assets"
  UNIT_FILE="jansho-dev-server.service"
  UNIT_PATH="/opt/jansho-dev"
else
  DEPLOY_PATH="${DEPLOY_PATH:-/opt/jansho}"
  SERVICE_NAME="${SERVICE_NAME:-jansho-server}"
  PORT="${PORT:-8080}"
  APP_ENV_VALUE=prod
  AUTH_DEV_MODE=false
  PUBLIC_URL="https://api.jansho.com"
  CASHFREE_ENV_VALUE=production
  FIREBASE_PROJECT="jansho"
  FIREBASE_API_KEY_VALUE="AIzaSyBQMaUWU7eRxtbYx9kippT7_DVPq3clIVQ"
  S3_BUCKET_VALUE="jansho-assets"
  UNIT_FILE="jansho-server.service"
  UNIT_PATH="/opt/jansho"
fi

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

echo "Deploy user: $DEPLOY_USER"
echo "Deploy path: $DEPLOY_PATH"

if ! id "$DEPLOY_USER" >/dev/null 2>&1; then
  echo "User ${DEPLOY_USER} does not exist on this machine. On Amazon Linux the SSH user is ec2-user." >&2
  exit 1
fi

if ! command -v java >/dev/null 2>&1; then
  if command -v dnf >/dev/null 2>&1; then
    dnf install -y java-17-amazon-corretto-headless
  elif command -v yum >/dev/null 2>&1; then
    yum install -y java-17-amazon-corretto-headless
  else
    echo "Java 17 not found. Install Amazon Corretto 17, then re-run." >&2
    exit 1
  fi
fi

java -version

mkdir -p "$DEPLOY_PATH"
if [[ ! -f "$DEPLOY_PATH/env" ]]; then
  cat > "$DEPLOY_PATH/env" <<EOF
APP_ENV=${APP_ENV_VALUE}
PORT=${PORT}
AUTH_DEV_MODE=${AUTH_DEV_MODE}
JWT_SECRET=
JWT_ISSUER=jansho
MONGODB_PASSWORD=
MONGODB_DB=jansho
ADMIN_USERNAME=bhargav
ADMIN_PASSWORD=
FIREBASE_PROJECT_ID=${FIREBASE_PROJECT}
FIREBASE_API_KEY=${FIREBASE_API_KEY_VALUE}
PUBLIC_API_BASE_URL=${PUBLIC_URL}
S3_BUCKET=${S3_BUCKET_VALUE}
AWS_REGION=ap-south-1
REQUIRE_S3=false
CASHFREE_APP_ID=
CASHFREE_SECRET_KEY=
CASHFREE_ENV=${CASHFREE_ENV_VALUE}
EOF
  chmod 600 "$DEPLOY_PATH/env"
  echo "Created $DEPLOY_PATH/env — edit secrets before starting."
fi

chown -R "$DEPLOY_USER:$DEPLOY_USER" "$DEPLOY_PATH"

UNIT_SRC="$SCRIPT_DIR/$UNIT_FILE"
echo "Mode: $MODE  port: $PORT  service: $SERVICE_NAME"
UNIT_DST="/etc/systemd/system/${SERVICE_NAME}.service"
sed "s/^User=.*/User=${DEPLOY_USER}/" "$UNIT_SRC" | sed "s|${UNIT_PATH}|${DEPLOY_PATH}|g" > "$UNIT_DST"

systemctl daemon-reload
systemctl enable "$SERVICE_NAME"
echo "Enabled ${SERVICE_NAME}. Place jansho-server-all.jar in ${DEPLOY_PATH} then: systemctl start ${SERVICE_NAME}"

# Allow CI user to restart without password
SUDOERS_FILE="/etc/sudoers.d/${SERVICE_NAME}"
echo "${DEPLOY_USER} ALL=(root) NOPASSWD: /bin/systemctl restart ${SERVICE_NAME}, /bin/systemctl is-active ${SERVICE_NAME}, /bin/systemctl status ${SERVICE_NAME}" > "$SUDOERS_FILE"
chmod 440 "$SUDOERS_FILE"
echo "Wrote $SUDOERS_FILE"
echo "Bootstrap complete."
