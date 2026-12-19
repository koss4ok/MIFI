#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
{
  echo '$ curl -s http://127.0.0.1:19093/api/v2/alerts'
  curl -fsS http://127.0.0.1:19093/api/v2/alerts | python3 -m json.tool
} | tee evidence/alertmanager.txt
