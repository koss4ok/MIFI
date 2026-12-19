#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export PATH="$HOME/.local/opt/go/bin:$HOME/.local/bin:$PATH"
mkdir -p evidence
gofmt -w ./*.go
go mod tidy
go test -v ./... | tee evidence/tests-baseline.txt
go test -run='^$' -bench=BenchmarkObserve -benchmem -count=3 | tee evidence/baseline.txt
