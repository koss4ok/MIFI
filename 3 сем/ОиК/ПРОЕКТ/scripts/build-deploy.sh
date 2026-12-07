#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

if docker info >/dev/null 2>&1; then
  minikube image build -t sentiment-api:1.0.0 .
elif getent group docker | grep -q ":${USER}\>"; then
  sg docker -c "cd '$ROOT' && minikube image build -t sentiment-api:1.0.0 ."
else
  echo "Docker daemon access is required (add the user to the docker group)." >&2
  exit 1
fi

kubectl apply -f kubernetes.yaml
kubectl rollout restart deployment/sentiment-api -n monitoring
kubectl rollout status deployment/sentiment-api -n monitoring --timeout=180s
kubectl get pods,svc,ingress,hpa -n monitoring -o wide
