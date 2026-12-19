#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export PATH="$HOME/.local/bin:$PATH"
{
  for i in {1..16}; do
    date -u '+%Y-%m-%dT%H:%M:%SZ'
    kubectl get hpa stream-service
    kubectl get deployment stream-service
    sleep 15
  done
} | tee evidence/scaling-extra.txt
