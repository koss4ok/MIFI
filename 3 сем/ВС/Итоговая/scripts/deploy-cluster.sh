#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export PATH="$HOME/.local/bin:$PATH"
kind load docker-image stream-service:local --name stream-lab
bash k8s/deploy.sh
for app in redis stream-service prometheus grafana alertmanager; do
  kubectl rollout status "deployment/$app" --timeout=300s
done
kubectl get pods,svc,hpa,ingress -o wide
