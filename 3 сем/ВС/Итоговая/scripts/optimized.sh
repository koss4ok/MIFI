#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export PATH="$HOME/.local/opt/go/bin:$HOME/.local/bin:$PATH"
gofmt -w ./*.go cmd/load/*.go
go test -v ./... | tee evidence/tests-optimized.txt
go test -run='^$' -bench=BenchmarkObserve -benchmem -count=3 | tee evidence/optimized.txt
CGO_ENABLED=1 go test -race ./... | tee evidence/race.txt
