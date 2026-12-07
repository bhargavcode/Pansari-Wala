#!/usr/bin/env bash
# One-time EC2 bootstrap (run on the instance as a sudo-capable user).
# Usage: sudo bash scripts/bootstrap-ec2.sh [deploy_user]
set -euo pipefail

DEPLOY_USER="${1:-${SUDO_USER:-ubuntu}}"
DEPLOY_PATH="${DEPLOY_PATH:-/opt/jansho-dev}"
SERVICE_NAME="${SERVICE_NAME:-jansho-dev-server}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

echo "Deploy user: $DEPLOY_USER"
echo "Deploy path: $DEPLOY_PATH"

if ! command -v java >/dev/null 2>&1; then
  echo "Java not found. Install Temurin/Corretto 17 first, then re-run." >&2
  exit 1
fi

java -version

mkdir -p "$DEPLOY_PATH"
if [[ ! -f "$DEPLOY_PATH/env" ]]; then
  cat > "$DEPLOY_PATH/env" <<'EOF'
APP_ENV=dev
PORT=8080
JWT_SECRET=change-me
JWT_ISSUER=pansariwala
MONGODB_PASSWORD=
MONGODB_DB=pansariwala
AUTH_DEV_MODE=true
# Production box only. Leave these unset on the dev instance.
# APP_ENV=prod
# JWT_SECRET=<unique 32+ characters, not the dev secret>
# MONGODB_URI=mongodb+srv://janshomaster_db_user:<db_password>@jansho.ek6od3a.mongodb.net/
# FIREBASE_PROJECT_ID=<ProdApps project id>
# FIREBASE_API_KEY=<ProdApps api key from google-services.json>
# FCM_SERVICE_ACCOUNT_FILE=/opt/pansari/prod-firebase-sa.json
# AUTH_DEV_MODE=false
# PUBLIC_API_BASE_URL=https://api.jansho.com
# S3_BUCKET=<prod bucket>
# AWS_REGION=ap-south-1
# Prefer an EC2 instance role. If you must use keys, put them only in this file.
# AWS_ACCESS_KEY_ID=
# AWS_SECRET_ACCESS_KEY=
# RAZORPAY_KEY_ID=
# RAZORPAY_KEY_SECRET=
# CASHFREE_APP_ID=
# CASHFREE_SECRET_KEY=
# CASHFREE_ENV=production
SMS_API_URL=
SMS_API_TOKEN=
PASSWORD_SALT=
ADMIN_USERNAME=bhargav
ADMIN_PASSWORD=
S3_BUCKET=pansariwala-assets
AWS_REGION=ap-south-1
AWS_ACCESS_KEY_ID=
AWS_SECRET_ACCESS_KEY=
# Optional CloudFront / custom CDN origin (empty = https://BUCKET.s3.REGION.amazonaws.com)
S3_PUBLIC_BASE_URL=
# Fail startup if S3 keys missing (set true after keys are filled)
REQUIRE_S3=false
PUBLIC_BASE_URL=https://dev.api.jansho.com
RAZORPAY_KEY_ID=
RAZORPAY_KEY_SECRET=
# Cashfree (CI deploy keeps these in sync from GitHub secrets)
CASHFREE_APP_ID=
CASHFREE_SECRET_KEY=
CASHFREE_ENV=sandbox
PUBLIC_API_BASE_URL=https://dev.api.jansho.com
FIREBASE_PROJECT_ID=jansho-dev
EOF
  chmod 600 "$DEPLOY_PATH/env"
  echo "Created $DEPLOY_PATH/env — edit secrets before starting."
fi

chown -R "$DEPLOY_USER:$DEPLOY_USER" "$DEPLOY_PATH"

UNIT_SRC="$SCRIPT_DIR/jansho-server.service"
UNIT_DST="/etc/systemd/system/${SERVICE_NAME}.service"
sed "s/^User=.*/User=${DEPLOY_USER}/" "$UNIT_SRC" | sed "s|/opt/pansari|${DEPLOY_PATH}|g" > "$UNIT_DST"

systemctl daemon-reload
systemctl enable "$SERVICE_NAME"
echo "Enabled ${SERVICE_NAME}. Place pansari-server-all.jar in ${DEPLOY_PATH} then: systemctl start ${SERVICE_NAME}"

# Allow CI user to restart without password
SUDOERS_FILE="/etc/sudoers.d/${SERVICE_NAME}"
echo "${DEPLOY_USER} ALL=(root) NOPASSWD: /bin/systemctl restart ${SERVICE_NAME}, /bin/systemctl is-active ${SERVICE_NAME}, /bin/systemctl status ${SERVICE_NAME}" > "$SUDOERS_FILE"
chmod 440 "$SUDOERS_FILE"
echo "Wrote $SUDOERS_FILE"
echo "Bootstrap complete."
