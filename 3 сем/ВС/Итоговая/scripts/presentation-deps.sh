#!/usr/bin/env bash
set -euo pipefail
apt-get update
DEBIAN_FRONTEND=noninteractive apt-get install -y libreoffice-writer libreoffice-impress python3-venv poppler-utils
