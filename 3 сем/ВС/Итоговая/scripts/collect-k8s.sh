#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export PATH="$HOME/.local/opt/go/bin:$HOME/.local/bin:$PATH"
{
  echo '$ kubectl get nodes'
  kubectl get nodes
  echo '$ kubectl get pods,svc,hpa,ingress'
  kubectl get pods,svc,hpa,ingress
  echo '$ kubectl get hpa stream-service -o yaml'
  kubectl get hpa stream-service -o yaml
  echo '$ docker image inspect stream-service:local'
  docker image inspect stream-service:local --format 'size={{.Size}} bytes'
} > evidence/kubernetes.txt
cat evidence/kubernetes.txt
