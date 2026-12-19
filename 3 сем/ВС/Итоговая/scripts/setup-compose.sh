#!/usr/bin/env bash
set -euo pipefail
mkdir -p "$HOME/.docker/cli-plugins"
curl -fsSL --retry 3 -o "$HOME/.docker/cli-plugins/docker-compose" https://github.com/docker/compose/releases/download/v2.36.2/docker-compose-linux-x86_64
chmod +x "$HOME/.docker/cli-plugins/docker-compose"
docker compose version
