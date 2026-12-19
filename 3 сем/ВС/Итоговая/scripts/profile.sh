#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export PATH="$HOME/.local/opt/go/bin:$PATH"
{
  echo '$ go tool pprof -top http://127.0.0.1:18082/debug/pprof/profile?seconds=20'
  go tool pprof -top 'http://127.0.0.1:18082/debug/pprof/profile?seconds=20'
} > evidence/profile.txt 2>&1
cat evidence/profile.txt
