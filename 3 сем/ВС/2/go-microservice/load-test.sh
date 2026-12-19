#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
bash docker-wsl.sh build -f Dockerfile.wrk -t go-microservice-wrk .
mkdir -p results
{
  echo '$ bash docker-wsl.sh compose ps'
  bash docker-wsl.sh compose ps
  echo '$ docker run --rm --network host go-microservice-wrk -t12 -c500 -d60s http://localhost:8080/api/users'
  bash docker-wsl.sh run --rm --network host go-microservice-wrk -t12 -c500 -d60s http://localhost:8080/api/users
} 2>&1 | tee results/wrk.txt
