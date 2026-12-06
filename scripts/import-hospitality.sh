#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
MSYS_NO_PATHCONV=1 docker compose exec back java -jar /app/app.jar import-hospitality
