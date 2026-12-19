#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
{
  echo '$ curl -s http://127.0.0.1:18080/analyze -H Content-Type:application/json -d ...'
  curl -fsS http://127.0.0.1:18080/analyze -H 'Content-Type: application/json' \
    -d '{"timestamp":"2026-01-01T00:00:00Z","cpu":50,"rps":500}'
  echo
  echo '$ curl -s http://127.0.0.1:18080/metrics | grep "^stream_samples_total"'
  curl -fsS http://127.0.0.1:18080/metrics | grep '^stream_samples_total'
} | tee evidence/ingress.txt
