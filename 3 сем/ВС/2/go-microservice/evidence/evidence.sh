#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."

# A separate Compose project, ports and volume protect the original service data.
compose=(bash ./docker-wsl.sh compose -p microservice-evidence -f docker-compose.yml -f evidence/compose.yml)
url=http://localhost:18080
body='{"name":"Evidence","email":"evidence@example.com"}'

prepare() {
  "${compose[@]}" up -d --no-build >/dev/null 2>&1
  for attempt in {1..45}; do
    if curl -fsS "$url/api/users" >/dev/null 2>&1; then return; fi
    if [ "$attempt" -eq 45 ]; then echo "Service did not become ready" >&2; return 1; fi
    sleep 1
  done
}

create() {
  printf '$ curl -sS -w "\\nHTTP %%{http_code}\\n" -X POST %s/api/users -H "Content-Type: application/json" -d '\''%s'\''\n' "$url" "$body"
  local response
  response=$(curl -sS -w '\nHTTP %{http_code}\n' -X POST "$url/api/users" -H 'Content-Type: application/json' -d "$body")
  printf '%s\n' "$response"
  id=$(printf '%s\n' "$response" | sed -n 's/.*"id":\([0-9][0-9]*\).*/\1/p')
  test -n "$id"
}

delete_user() {
  printf '$ curl -sS -w "\\nHTTP %%{http_code}\\n" -X DELETE %s/api/users/%s\n' "$url" "$id"
  curl -sS -w '\nHTTP %{http_code}\n' -X DELETE "$url/api/users/$id"
}

case "${1:-}" in
  build)
    mkdir -p results
    echo '$ bash docker-wsl.sh build -t go-microservice-evidence-build . > results/evidence-build.log 2>&1'
    if ! bash docker-wsl.sh build -t go-microservice-evidence-build . > results/evidence-build.log 2>&1; then
      cat results/evidence-build.log >&2
      exit 1
    fi
    echo '$ tail -n 12 results/evidence-build.log'
    tail -n 12 results/evidence-build.log
    ;;
  docker)
    prepare
    echo '$ bash docker-wsl.sh compose -p microservice-evidence -f docker-compose.yml -f evidence/compose.yml up -d --no-build'
    "${compose[@]}" up -d --no-build 2>&1
    echo '$ bash docker-wsl.sh compose -p microservice-evidence -f docker-compose.yml -f evidence/compose.yml ps -a'
    "${compose[@]}" ps -a
    echo '$ bash docker-wsl.sh images go-microservice-local'
    bash docker-wsl.sh images go-microservice-local
    ;;
  crud)
    prepare
    create
    printf '$ curl -sS %s/api/users\n' "$url"
    curl -sS "$url/api/users"; echo
    printf '$ curl -sS %s/api/users/%s\n' "$url" "$id"
    curl -sS "$url/api/users/$id"; echo
    updated='{"name":"Evidence Updated","email":"evidence@example.com"}'
    printf '$ curl -sS -X PUT %s/api/users/%s -H "Content-Type: application/json" -d '\''%s'\''\n' "$url" "$id" "$updated"
    curl -sS -X PUT "$url/api/users/$id" -H 'Content-Type: application/json' -d "$updated"; echo
    delete_user
    printf '$ curl -sS -w "\\nHTTP %%{http_code}\\n" %s/api/users/%s\n' "$url" "$id"
    curl -sS -w '\nHTTP %{http_code}\n' "$url/api/users/$id"
    ;;
  validation)
    prepare
    printf '$ curl -sS -w "\\nHTTP %%{http_code}\\n" -X POST %s/api/users -d '\''{"name":'\''\n' "$url"
    curl -sS -w '\nHTTP %{http_code}\n' -X POST "$url/api/users" -d '{"name":'
    printf '$ curl -sS -w "\\nHTTP %%{http_code}\\n" -X POST %s/api/users -d '\''{"name":"A","email":"invalid"}'\''\n' "$url"
    curl -sS -w '\nHTTP %{http_code}\n' -X POST "$url/api/users" -d '{"name":"A","email":"invalid"}'
    printf '$ curl -sS -w "\\nHTTP %%{http_code}\\n" %s/api/users/abc\n' "$url"
    curl -sS -w '\nHTTP %{http_code}\n' "$url/api/users/abc"
    ;;
  events)
    prepare
    create
    delete_user
    echo '$ bash docker-wsl.sh compose -p microservice-evidence -f docker-compose.yml -f evidence/compose.yml logs --no-color --tail=100 app | grep -E "audit action=|notification action=" | tail -n 6'
    "${compose[@]}" logs --no-color --tail=100 app | grep -E 'audit action=|notification action=' | tail -n 6
    ;;
  minio)
    prepare
    create
    printf '$ curl -sS -w "\\nHTTP %%{http_code}\\n" -X POST %s/api/backups/users\n' "$url"
    curl -sS -w '\nHTTP %{http_code}\n' -X POST "$url/api/backups/users"
    printf '$ curl -sS -w "\\nHTTP %%{http_code}\\n" %s/api/backups/users\n' "$url"
    curl -sS -w '\nHTTP %{http_code}\n' "$url/api/backups/users"
    delete_user
    ;;
  metrics)
    prepare
    printf '$ curl -sS %s/api/users\n' "$url"
    curl -sS "$url/api/users"; echo
    printf '$ curl -sS -w "\\nHTTP %%{http_code}\\n" %s/api/users/999999\n' "$url"
    curl -sS -w '\nHTTP %{http_code}\n' "$url/api/users/999999"
    printf '$ curl -sS %s/metrics | grep -E "^http_requests_total|^http_request_duration_seconds_count"\n' "$url"
    curl -sS "$url/metrics" | grep -E '^http_requests_total|^http_request_duration_seconds_count'
    ;;
  rate)
    prepare
    echo '$ bash docker-wsl.sh run --rm --network host go-microservice-wrk -t2 -c20 -d3s http://localhost:18080/api/users'
    bash docker-wsl.sh run --rm --network host go-microservice-wrk -t2 -c20 -d3s "$url/api/users"
    printf '$ curl -sS %s/metrics | grep "status=\\"429\\""\n' "$url"
    curl -sS "$url/metrics" | grep 'status="429"'
    ;;
  test)
    echo '$ bash evidence/test-go.sh'
    bash evidence/test-go.sh
    ;;
  race)
    echo '$ bash evidence/test-race.sh'
    bash evidence/test-race.sh
    ;;
  *) echo "Unknown evidence case" >&2; exit 2 ;;
esac
