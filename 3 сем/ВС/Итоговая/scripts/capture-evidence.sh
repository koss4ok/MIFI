#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
case "${1:-}" in
  quality) command='cat evidence/tests-optimized.txt evidence/race.txt' ;;
  optimization) command='cat evidence/baseline.txt evidence/optimized.txt' ;;
  cluster) command='$HOME/.local/bin/kubectl get pods,svc,hpa,ingress' ;;
  smoke) command='head -n 18 evidence/smoke.txt' ;;
  ingress) command='cat evidence/ingress.txt' ;;
  grafana) command='curl -su admin:admin localhost:13000/api/search | python3 -m json.tool --no-ensure-ascii' ;;
  alert) command='cat evidence/alertmanager.txt' ;;
  load) command='tail -n 5 evidence/load-500.txt; cat evidence/load-1000.txt' ;;
  scaling) command='cat evidence/scaling-selection.txt' ;;
  profile) command='head -n 22 evidence/profile.txt' ;;
  compose) command='DOCKER_CONFIG=/tmp/stream-lab-docker-config docker compose ps' ;;
  *) echo "unknown capture: ${1:-}" >&2; exit 2 ;;
esac
bash scripts/terminal-capture.sh "$command" "$1"
