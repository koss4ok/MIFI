#!/usr/bin/env bash
set -euo pipefail
export PATH="$HOME/.local/bin:$PATH"
kubectl -n ingress-nginx port-forward svc/ingress-nginx-controller 18080:80 &
p1=$!
kubectl port-forward svc/grafana 13000:3000 &
p2=$!
kubectl port-forward svc/prometheus 19090:9090 &
p3=$!
kubectl port-forward svc/stream-service 18082:8080 &
p4=$!
trap 'kill "$p1" "$p2" "$p3" "$p4" 2>/dev/null || true' EXIT INT TERM
wait
