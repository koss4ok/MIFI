#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
for name in quality optimization cluster smoke ingress grafana alert load scaling profile compose; do
  echo "Capturing $name"
  bash scripts/capture-evidence.sh "$name"
done
