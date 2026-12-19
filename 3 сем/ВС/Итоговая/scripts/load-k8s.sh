#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export PATH="$HOME/.local/opt/go/bin:$HOME/.local/bin:$PATH"
go build -o /tmp/stream-load ./cmd/load
echo '$ /tmp/stream-load -url http://127.0.0.1:18080/analyze -rate 500 -duration 5m' | tee evidence/load-500.txt
/tmp/stream-load -url http://127.0.0.1:18080/analyze -rate 500 -duration 5m | tee -a evidence/load-500.txt &
load_pid=$!
{
  while kill -0 "$load_pid" 2>/dev/null; do
    date -u '+%Y-%m-%dT%H:%M:%SZ'
    kubectl get hpa stream-service
    kubectl get deployment stream-service
    sleep 15
  done
} | tee evidence/scaling.txt
wait "$load_pid"
echo '$ /tmp/stream-load -url http://127.0.0.1:18080/analyze -rate 1000 -duration 1m' | tee evidence/load-1000.txt
/tmp/stream-load -url http://127.0.0.1:18080/analyze -rate 1000 -duration 1m | tee -a evidence/load-1000.txt
