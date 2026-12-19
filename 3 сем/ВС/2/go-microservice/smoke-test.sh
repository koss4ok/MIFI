#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
echo '$ bash docker-wsl.sh compose start'
bash docker-wsl.sh compose start
for attempt in {1..30}; do
  if curl -fsS http://localhost:9000/minio/health/live >/dev/null 2>&1 && curl -fsS http://localhost:8080/api/users >/dev/null 2>&1; then
    break
  fi
  if [ "$attempt" -eq 30 ]; then echo 'Services did not become ready' >&2; exit 1; fi
  sleep 1
done
echo '$ bash docker-wsl.sh compose ps'
bash docker-wsl.sh compose ps
echo '$ POST /api/users'
user=$(curl -fsS -X POST http://localhost:8080/api/users -H 'Content-Type: application/json' -d '{"name":"Anna","email":"anna@example.com"}')
echo "$user"
id=$(printf '%s' "$user" | sed -n 's/.*"id":\([0-9][0-9]*\).*/\1/p')
test -n "$id"
echo '$ GET /api/users/{id}'
curl -fsS "http://localhost:8080/api/users/$id"
echo '$ PUT /api/users/{id}'
curl -fsS -X PUT "http://localhost:8080/api/users/$id" -H 'Content-Type: application/json' -d '{"name":"Anna Updated","email":"anna@example.com"}'
echo '$ POST /api/backups/users'
curl -fsS -X POST http://localhost:8080/api/backups/users
echo '$ GET /api/backups/users'
curl -fsS http://localhost:8080/api/backups/users
echo
echo '$ DELETE /api/users/{id}'
curl -fsS -o /dev/null -w 'HTTP %{http_code}\n' -X DELETE "http://localhost:8080/api/users/$id"
echo '$ GET /metrics (selected lines)'
curl -fsS http://localhost:8080/metrics | awk '/^http_requests_total\{endpoint="\/api\/users",method="POST"/ || /^http_request_duration_seconds_count\{endpoint="\/api\/users",method="POST"/'
