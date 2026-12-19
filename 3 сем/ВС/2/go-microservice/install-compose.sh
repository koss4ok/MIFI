#!/usr/bin/env bash
set -euo pipefail
dest="${HOME}/.cache/opencode-docker/cli-plugins"
mkdir -p "$dest"
curl -fL --retry 3 'https://github.com/docker/compose/releases/download/v2.29.7/docker-compose-linux-x86_64' -o "$dest/docker-compose"
chmod 755 "$dest/docker-compose"
"$dest/docker-compose" version
