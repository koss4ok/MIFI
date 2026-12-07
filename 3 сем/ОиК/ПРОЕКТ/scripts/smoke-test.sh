#!/usr/bin/env bash
set -euo pipefail

NAMESPACE="${NAMESPACE:-monitoring}"
LOCAL_PORT="${LOCAL_PORT:-18088}"
kubectl port-forward -n "$NAMESPACE" svc/sentiment-api "${LOCAL_PORT}:80" \
  >/tmp/sentiment-api-port-forward.log 2>&1 &
PF_PID=$!
trap 'kill "$PF_PID" >/dev/null 2>&1 || true' EXIT

for _ in $(seq 1 30); do
  if curl --silent --fail "http://127.0.0.1:${LOCAL_PORT}/healthz" >/dev/null; then
    break
  fi
  sleep 1
done

curl --silent --show-error --fail --get \
  --data-urlencode 'text=I love this great service' \
  "http://127.0.0.1:${LOCAL_PORT}/api/sentiment"
echo
curl --silent --show-error --fail --get \
  --data-urlencode 'text=ужасно и плохо' \
  "http://127.0.0.1:${LOCAL_PORT}/api/sentiment"
echo
curl --silent --show-error --fail --get \
  --data-urlencode 'text=ordinary words' \
  "http://127.0.0.1:${LOCAL_PORT}/api/sentiment"
echo
curl --silent --show-error --fail \
  "http://127.0.0.1:${LOCAL_PORT}/actuator/prometheus"
