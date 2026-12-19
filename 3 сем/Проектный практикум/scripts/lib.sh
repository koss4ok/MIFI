#!/usr/bin/env bash
# Общие функции для скриптов запуска и проверки.

resolve_java() {
  local candidate
  if [ -n "${JAVA_BIN:-}" ]; then
    if command -v "$JAVA_BIN" >/dev/null 2>&1; then
      command -v "$JAVA_BIN"
      return 0
    fi
    if [ -x "$JAVA_BIN" ]; then
      printf '%s\n' "$JAVA_BIN"
      return 0
    fi
    echo "Ошибка: указанный JAVA_BIN не найден или не исполняемый: $JAVA_BIN" >&2
    return 1
  fi
  if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then
    printf '%s\n' "$JAVA_HOME/bin/java"
    return 0
  fi
  if command -v java >/dev/null 2>&1; then
    command -v java
    return 0
  fi
  for candidate in \
    "$PWD/.tools/jdk/bin/java" \
    "$ROOT_DIR/.tools/jdk/bin/java" \
    "$HOME/.local/opt/jdk-17/bin/java" \
    "$HOME/.local/opt/jdk/bin/java" \
    "$HOME/.sdkman/candidates/java/current/bin/java"; do
    if [ -x "$candidate" ]; then
      printf '%s\n' "$candidate"
      return 0
    fi
  done
  return 1
}

setup_java_env() {
  local java_bin java_real
  if ! java_bin="$(resolve_java)"; then
    echo "Ошибка: Java не найдена." >&2
    echo "Установите JDK 17+ и добавьте java в PATH, либо задайте JAVA_HOME или JAVA_BIN." >&2
    echo "Также можно разместить JDK в каталоге проекта .tools/jdk." >&2
    return 1
  fi
  java_real="$(readlink -f "$java_bin" 2>/dev/null || printf '%s\n' "$java_bin")"
  if [ -z "${JAVA_HOME:-}" ] || [ ! -x "$JAVA_HOME/bin/java" ]; then
    JAVA_HOME="$(cd "$(dirname "$java_real")/.." && pwd)"
  fi
  export JAVA_HOME
  export PATH="$JAVA_HOME/bin:$PATH"
  JAVA_BIN="$java_bin"
  export JAVA_BIN
}
