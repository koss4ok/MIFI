#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
# shellcheck source=scripts/lib.sh
source "$ROOT_DIR/scripts/lib.sh"
setup_java_env
cd "$ROOT_DIR"

JAR="target/referral-friends-service.jar"
if [ ! -f "$JAR" ]; then
  ./mvnw -q -DskipTests package
fi

export PORT="${PORT:-8080}"
export DB_PATH="${DB_PATH:-data/demo.db}"
export SEED_DEMO="${SEED_DEMO:-true}"

exec "$JAVA_BIN" -jar "$JAR" --port="$PORT" --db="$DB_PATH"
