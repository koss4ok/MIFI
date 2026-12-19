#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
kubectl create configmap prometheus-config --from-file=prometheus.yml=k8s/prometheus.yml --from-file=alerts.yml=monitoring/alerts.yml --dry-run=client -o yaml | kubectl apply -f -
kubectl create configmap alertmanager-config --from-file=monitoring/alertmanager.yml --dry-run=client -o yaml | kubectl apply -f -
kubectl create configmap grafana-datasource --from-file=monitoring/datasource.yml --dry-run=client -o yaml | kubectl apply -f -
kubectl create configmap grafana-providers --from-file=monitoring/dashboards.yml --dry-run=client -o yaml | kubectl apply -f -
kubectl create configmap grafana-dashboards --from-file=monitoring/dashboards --dry-run=client -o yaml | kubectl apply -f -
kubectl apply -f k8s/stack.yml
