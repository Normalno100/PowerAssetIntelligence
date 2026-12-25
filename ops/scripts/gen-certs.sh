#!/usr/bin/env bash
# Generates the local development credentials required by docker-compose.yml:
#   - ops/nginx/ssl/server.crt + server.key  (self-signed TLS certificate)
#   - ops/nginx/.htpasswd                    (basic auth for /grafana/ and /prometheus/)
#
# Usage:
#   bash ops/scripts/gen-certs.sh [--force]
#
# Environment overrides:
#   CERT_CN            certificate common name (default: localhost)
#   CERT_EXTRA_SAN     extra SAN entries, e.g. "DNS:dev.example.com,IP:10.0.0.5"
#   CERT_DAYS          certificate validity in days (default: 825)
#   HTPASSWD_USER      basic-auth username (default: admin)
#   HTPASSWD_PASSWORD  basic-auth password (prompted interactively when unset)
set -euo pipefail

usage() {
  cat <<'EOF'
Usage: bash ops/scripts/gen-certs.sh [--force]

Generates ops/nginx/ssl/server.crt, ops/nginx/ssl/server.key and
ops/nginx/.htpasswd for local docker-compose runs.

Options:
  -f, --force   regenerate files even if they already exist
  -h, --help    show this help

Environment:
  CERT_CN            certificate common name (default: localhost)
  CERT_EXTRA_SAN     extra SAN entries, e.g. "DNS:dev.example.com,IP:10.0.0.5"
  CERT_DAYS          certificate validity in days (default: 825)
  HTPASSWD_USER      basic-auth username (default: admin)
  HTPASSWD_PASSWORD  basic-auth password (prompted interactively when unset)
EOF
}

FORCE=0
for arg in "$@"; do
  case "$arg" in
    -f|--force) FORCE=1 ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      echo "Unknown option: $arg" >&2
      usage >&2
      exit 1
      ;;
  esac
done

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
OPS_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
SSL_DIR="$OPS_DIR/nginx/ssl"
CERT_FILE="$SSL_DIR/server.crt"
KEY_FILE="$SSL_DIR/server.key"
HTPASSWD_FILE="$OPS_DIR/nginx/.htpasswd"

CERT_CN="${CERT_CN:-localhost}"
CERT_DAYS="${CERT_DAYS:-825}"
CERT_EXTRA_SAN="${CERT_EXTRA_SAN:-}"
HTPASSWD_USER="${HTPASSWD_USER:-admin}"

if ! command -v openssl >/dev/null 2>&1; then
  echo "Error: openssl is required to generate certificates and password hashes." >&2
  exit 1
fi

mkdir -p "$SSL_DIR"

# ─── TLS certificate ───
if [ -f "$CERT_FILE" ] && [ -f "$KEY_FILE" ] && [ "$FORCE" -eq 0 ]; then
  echo "TLS certificate already exists at $SSL_DIR (use --force to regenerate)."
else
  SAN="DNS:localhost,DNS:${CERT_CN},IP:127.0.0.1,IP:::1"
  if [ -n "$CERT_EXTRA_SAN" ]; then
    SAN="${SAN},${CERT_EXTRA_SAN}"
  fi

  TMP_CONFIG="$(mktemp)"
  trap 'rm -f "$TMP_CONFIG"' EXIT

  cat > "$TMP_CONFIG" <<EOF
[req]
distinguished_name = dn
x509_extensions = v3_ext
prompt = no

[dn]
CN = ${CERT_CN}

[v3_ext]
basicConstraints = CA:FALSE
keyUsage = digitalSignature, keyEncipherment
extendedKeyUsage = serverAuth
subjectAltName = ${SAN}
EOF

  openssl req -x509 -nodes -newkey rsa:2048 \
    -keyout "$KEY_FILE" \
    -out "$CERT_FILE" \
    -days "$CERT_DAYS" \
    -config "$TMP_CONFIG"

  chmod 600 "$KEY_FILE"
  chmod 644 "$CERT_FILE"

  rm -f "$TMP_CONFIG"
  trap - EXIT
  echo "Generated self-signed TLS certificate: $CERT_FILE"
fi

# ─── Basic-auth credentials ───
if [ -f "$HTPASSWD_FILE" ] && [ "$FORCE" -eq 0 ]; then
  echo "Basic-auth file already exists at $HTPASSWD_FILE (use --force to regenerate)."
else
  PASSWORD="${HTPASSWD_PASSWORD:-}"
  if [ -z "$PASSWORD" ]; then
    if [ ! -t 0 ]; then
      echo "Error: HTPASSWD_PASSWORD is not set and no TTY is available for prompting." >&2
      exit 1
    fi
    read -r -s -p "Password for basic-auth user '${HTPASSWD_USER}': " PASSWORD
    echo
    read -r -s -p "Repeat password: " PASSWORD_CONFIRM
    echo
    if [ "$PASSWORD" != "$PASSWORD_CONFIRM" ]; then
      echo "Error: passwords do not match." >&2
      exit 1
    fi
  fi
  if [ -z "$PASSWORD" ]; then
    echo "Error: password must not be empty." >&2
    exit 1
  fi

  HASH="$(printf '%s\n' "$PASSWORD" | openssl passwd -apr1 -stdin)"
  printf '%s:%s\n' "$HTPASSWD_USER" "$HASH" > "$HTPASSWD_FILE"
  chmod 600 "$HTPASSWD_FILE"
  echo "Generated basic-auth file: $HTPASSWD_FILE (user: $HTPASSWD_USER)"
fi
