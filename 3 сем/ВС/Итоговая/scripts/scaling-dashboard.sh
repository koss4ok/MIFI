#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export PATH="$HOME/.local/bin:$PATH"
kubectl create configmap grafana-dashboards --from-file=monitoring/dashboards --dry-run=client -o yaml | kubectl apply -f -
kubectl rollout status deployment/prometheus --timeout=180s
kubectl rollout status deployment/grafana --timeout=180s
kubectl rollout status deployment/stream-service --timeout=180s
