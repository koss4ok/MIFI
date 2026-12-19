#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
docker build -t stream-service:local .
docker image inspect stream-service:local --format 'image={{.RepoTags}} size={{.Size}} bytes'
