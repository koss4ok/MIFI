#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
bash docker-wsl.sh run --rm \
  -v "$PWD:/app" -w /app \
  golang:1.23-alpine \
  sh -c 'apk add --no-cache gcc musl-dev >/tmp/race-setup.log 2>&1 && echo "\$ go test -race -v ./..." && go test -race -v ./... 2>/tmp/race-errors || { cat /tmp/race-setup.log /tmp/race-errors 2>/dev/null >&2; exit 1; }'
