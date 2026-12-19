#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
bash docker-wsl.sh run --rm -v "$PWD:/app" -w /app golang:1.23-alpine \
  sh -c 'apk add --no-cache gcc musl-dev && go test -race ./...'
