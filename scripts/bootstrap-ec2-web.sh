#!/usr/bin/env bash
# One-time EC2 setup: nginx + TLS + static web root for jansho.com
# Usage: sudo bash scripts/bootstrap-ec2-web.sh [domain] [deploy_user] [web_root]
# Example: sudo bash scripts/bootstrap-ec2-web.sh jansho.com ec2-user /var/www/jansho
set -euo pipefail

if [[ "$(uname -s)" != "Linux" ]]; then
  echo "Run this on the EC2 instance, not on $(uname -s)." >&2
  echo "Prod: ssh -i YOUR_KEY.pem ec2-user@13.205.224.12" >&2
  echo "Dev:  ssh -i YOUR_KEY.pem ec2-user@13.206.33.247" >&2
  exit 1
fi

DOMAIN="${1:-jansho.com}"
DEPLOY_USER="${2:-${SUDO_USER:-ec2-user}}"
WEB_ROOT="${3:-/var/www/jansho}"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
if [[ "$DOMAIN" == "dev" ]]; then
  NGINX_TEMPLATE="$SCRIPT_DIR/nginx-jansho-dev.conf"
  DEV_API_ONLY=1
else
  NGINX_TEMPLATE="$SCRIPT_DIR/nginx-jansho.conf"
  DEV_API_ONLY=0
fi

echo "Domain: $DOMAIN"
echo "Deploy user: $DEPLOY_USER"
echo "Web root: $WEB_ROOT"

if [[ "$(id -u)" -ne 0 ]]; then
  echo "Run as root (sudo)." >&2
  exit 1
fi

if ! id "$DEPLOY_USER" >/dev/null 2>&1; then
  echo "User ${DEPLOY_USER} does not exist on this machine. On Amazon Linux the SSH user is ec2-user." >&2
  exit 1
fi

# Amazon Linux 2023 / AL2. Ubuntu uses apt-get.
if command -v dnf >/dev/null 2>&1; then
  dnf install -y nginx certbot python3-certbot-nginx rsync
elif command -v yum >/dev/null 2>&1; then
  yum install -y nginx certbot python3-certbot-nginx rsync
elif command -v apt-get >/dev/null 2>&1; then
  apt-get update
  apt-get install -y nginx certbot python3-certbot-nginx rsync
else
  echo "No dnf, yum, or apt-get on this machine. Run this script on the EC2 instance." >&2
  exit 1
fi

mkdir -p "$WEB_ROOT" /var/www/certbot
chown -R "$DEPLOY_USER:$DEPLOY_USER" "$WEB_ROOT"

if [[ "$DEV_API_ONLY" == "1" ]]; then
  cp "$NGINX_TEMPLATE" /etc/nginx/conf.d/jansho-dev.conf
else
  sed -e "s/DOMAIN/${DOMAIN}/g" -e "s|WEB_ROOT|${WEB_ROOT}|g" "$NGINX_TEMPLATE" \
    > "/etc/nginx/conf.d/jansho.conf"
fi

# Placeholder page until first CI web deploy
cat > "${WEB_ROOT}/index.html" <<EOF
<!DOCTYPE html><html><head><meta charset="utf-8"><title>Jansho</title></head>
<body><h1>Jansho</h1><p>Web deploy pending. Run CI or scripts/deploy-web.sh.</p></body></html>
EOF
chown "$DEPLOY_USER:$DEPLOY_USER" "${WEB_ROOT}/index.html"

install -m 0755 "$SCRIPT_DIR/jansho-publish-web.sh" /usr/local/bin/jansho-publish-web
SUDOERS_FILE="/etc/sudoers.d/jansho-web"
echo "${DEPLOY_USER} ALL=(root) NOPASSWD: /usr/local/bin/jansho-publish-web" > "$SUDOERS_FILE"
chmod 440 "$SUDOERS_FILE"
echo "Wrote $SUDOERS_FILE"

nginx -t
systemctl enable nginx
systemctl start nginx

echo ""
echo "Security group: allow 80 and 443 from 0.0.0.0/0"
echo ""
if [[ "$DEV_API_ONLY" == "1" ]]; then
  echo "DNS:  A  dev.api.jansho.com  ->  this instance Elastic IP (13.206.33.247)"
  echo "After DNS propagates:"
  echo "  sudo certbot --nginx -d dev.api.jansho.com"
else
  echo "DNS on jansho.com (prod instance 13.205.224.12):"
  echo "  A  @    -> 13.205.224.12"
  echo "  A  www  -> 13.205.224.12   (or CNAME www -> jansho.com)"
  echo "  A  api  -> 13.205.224.12"
  echo "After DNS propagates:"
  echo "  sudo certbot --nginx -d ${DOMAIN} -d www.${DOMAIN} -d api.${DOMAIN}"
fi
echo "Bootstrap web complete."
