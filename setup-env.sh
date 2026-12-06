#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
if [ -e .env ]; then echo '.env already exists; not overwriting.'; exit 0; fi
command -v openssl >/dev/null || { echo 'OpenSSL is missing. Copy .env.example to .env and set random passwords manually.'; exit 1; }
umask 077
printf 'MYSQL_ROOT_PASSWORD=%s\nMYSQL_PASSWORD=%s\nJWT_SECRET=%s\n' "$(openssl rand -hex 24)" "$(openssl rand -hex 24)" "$(openssl rand -hex 48)" > .env
echo 'Created .env with random credentials. Keep this file private.'
