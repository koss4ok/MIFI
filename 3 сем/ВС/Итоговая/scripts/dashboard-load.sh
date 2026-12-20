#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export PATH="$HOME/.local/opt/go/bin:$HOME/.local/bin:$PATH"
export DOCKER_CONFIG="${DOCKER_CONFIG:-/tmp/stream-lab-docker-config}"
mkdir -p "$DOCKER_CONFIG"
if [ ! -e "$DOCKER_CONFIG/config.json" ]; then printf '{}\n' > "$DOCKER_CONFIG/config.json"; fi
docker compose start
curl -fsS http://127.0.0.1:8080/healthz
go run ./cmd/load -url "${LOAD_URL:-http://127.0.0.1:8080/analyze}" -rate 1000 -duration 2m | tee evidence/dashboard-load-stable.txt
