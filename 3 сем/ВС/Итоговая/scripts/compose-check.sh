#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export DOCKER_CONFIG="${TMPDIR:-/tmp}/stream-lab-docker-config"
mkdir -p "$DOCKER_CONFIG"
printf '{}\n' > "$DOCKER_CONFIG/config.json"
docker compose config --quiet
docker compose up -d --build
docker compose ps
