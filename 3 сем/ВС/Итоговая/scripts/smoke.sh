#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export PATH="$HOME/.local/bin:$PATH"
{
  echo '$ curl -s http://127.0.0.1:18082/healthz'
  curl -fsS http://127.0.0.1:18082/healthz
  echo '$ curl -s -X POST http://127.0.0.1:18080/analyze ...'
  curl -fsS http://127.0.0.1:18080/analyze -H 'Content-Type: application/json' \
    -d '{"timestamp":"2026-01-01T00:00:00Z","cpu":50,"rps":500}'
  echo
  echo '$ kubectl exec deployment/redis -- redis-cli GET stream:latest'
  # Asynchronous cache update is normally immediate, but is not a write-through guarantee.
  sleep 1
  kubectl exec deployment/redis -- redis-cli GET stream:latest
  echo '$ curl -s http://127.0.0.1:18080/metrics | grep stream_'
  curl -fsS http://127.0.0.1:18080/metrics | grep '^stream_' | head -20
} | tee evidence/smoke.txt
