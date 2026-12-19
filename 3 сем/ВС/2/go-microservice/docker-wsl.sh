#!/usr/bin/env bash
# Isolate credentials if the WSL Docker config references a Windows-only helper.
set -euo pipefail
export DOCKER_CONFIG="${HOME}/.cache/opencode-docker"
mkdir -p "$DOCKER_CONFIG"
if [ ! -f "$DOCKER_CONFIG/config.json" ]; then
  printf '{}\n' > "$DOCKER_CONFIG/config.json"
fi
if [ "${1:-}" = compose ] && ! docker compose version >/dev/null 2>&1; then
  echo "Docker Compose v2 is unavailable. Run: bash install-compose.sh" >&2
  exit 1
fi
if [ "${1:-}" = compose ] && ! docker buildx version >/dev/null 2>&1; then
  export DOCKER_BUILDKIT=0
  export COMPOSE_DOCKER_CLI_BUILD=0
fi
exec docker "$@"
