#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
bash docker-wsl.sh run --rm \
  -v "$PWD:/app" -w /app \
  golang:1.23-alpine \
  sh -c 'echo "\$ go test -v ./..."; go test -v ./... 2>/tmp/go-test-errors || { cat /tmp/go-test-errors >&2; exit 1; }'
