#!/usr/bin/env bash
# Автоматическая дымовая проверка всех обязательных сценариев через реальные HTTP-запросы.
# Требования: java 17+, curl, jq. Maven нужен только если jar ещё не собран.
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
# shellcheck source=scripts/lib.sh
source "$ROOT_DIR/scripts/lib.sh"
setup_java_env
cd "$ROOT_DIR"

JAR="${JAR:-target/referral-friends-service.jar}"
PORT="${SMOKE_PORT:-18080}"
BASE="http://127.0.0.1:$PORT"

if [ ! -f "$JAR" ]; then
  ./mvnw -q -DskipTests package
fi

TMP_DIR="$(mktemp -d)"
DB_FILE="$TMP_DIR/smoke.db"
SERVER_PID=""
HTTP_STATUS=""
RESP=""

cleanup() {
  if [ -n "$SERVER_PID" ] && kill -0 "$SERVER_PID" 2>/dev/null; then
    kill "$SERVER_PID" 2>/dev/null || true
    wait "$SERVER_PID" 2>/dev/null || true
  fi
  rm -rf "$TMP_DIR"
}
trap cleanup EXIT

start_server() {
  "$JAVA_BIN" -jar "$JAR" --port="$PORT" --db="$DB_FILE" --seed-demo >"$TMP_DIR/server.log" 2>&1 &
  SERVER_PID=$!
  for _ in $(seq 1 60); do
    if curl -sf "$BASE/health" >/dev/null 2>&1; then
      return 0
    fi
    sleep 0.2
  done
  echo "Сервер не запустился:" >&2
  cat "$TMP_DIR/server.log" >&2
  exit 1
}

stop_server() {
  kill "$SERVER_PID" 2>/dev/null || true
  wait "$SERVER_PID" 2>/dev/null || true
  SERVER_PID=""
}

# call <METHOD> <PATH> [X-User-Id] [JSON]
call() {
  local method="$1" path="$2" user="${3:-}" data="${4:-}"
  local args=(-sS -o "$TMP_DIR/response.json" -w '%{http_code}' -X "$method" "$BASE$path")
  if [ -n "$user" ]; then
    args+=(-H "X-User-Id: $user")
  fi
  if [ -n "$data" ]; then
    args+=(-H 'Content-Type: application/json' -d "$data")
  fi
  HTTP_STATUS="$(curl "${args[@]}")"
  RESP="$(cat "$TMP_DIR/response.json")"
}

fail() {
  echo "FAIL: $1" >&2
  echo "HTTP $HTTP_STATUS: $RESP" >&2
  exit 1
}

expect_status() {
  if [ "$HTTP_STATUS" != "$1" ]; then
    fail "ожидался HTTP $1, получен $HTTP_STATUS"
  fi
}

expect_json() {
  local filter="$1" expected="$2" message="$3"
  local actual
  actual="$(printf '%s' "$RESP" | jq -r "$filter")"
  if [ "$actual" != "$expected" ]; then
    fail "$message: ожидалось '$expected', получено '$actual'"
  fi
}

pass() {
  echo "PASS: $1"
}

start_server

# 1. Реферальный код пользователя U1
call GET /api/me/referral-code 1
expect_status 200
expect_json '.referralCode' 'DEMO0001' 'Код U1'
CODE_FIRST="$RESP"
call GET /api/me/referral-code 1
expect_status 200
[ "$RESP" = "$CODE_FIRST" ] || fail "Повторный запрос кода вернул другой ответ"
pass "1. Получение реферального кода"

# 2. Регистрация по действительному коду
call POST /api/users/register "" '{"login":"user6","referralCode":"DEMO0001"}'
expect_status 200
expect_json '.referrerId' '1' 'ID пригласившего'
expect_json '.id' '6' 'ID нового пользователя'
U6_CODE="$(printf '%s' "$RESP" | jq -r '.referralCode')"
echo "$U6_CODE" | grep -Eq '^[A-Z0-9]{8}$' || fail "Некорректный формат реферального кода"
call GET /api/me/invited 1
expect_status 200
expect_json '.count' '1' 'Количество приглашённых U1'
expect_json '.invited[0].login' 'user6' 'Логин приглашённого'
call GET /api/me/friends 1
expect_status 200
expect_json '.friends | length' '0' 'Список друзей U1 пуст'
call GET /api/me/friends 6
expect_status 200
expect_json '.friends | length' '0' 'Список друзей U6 пуст'
pass "2. Регистрация по действительному коду"

# 3. Регистрация с неизвестным кодом
call POST /api/users/register "" '{"login":"user_bad","referralCode":"ZZZZ9999"}'
expect_status 400
call GET /api/me/invited 1
expect_json '.count' '1' 'Количество приглашённых не изменилось'
pass "3. Регистрация с неизвестным кодом"

# 4-5. Отправка заявки и входящие заявки
call POST /api/friend-requests 2 '{"receiverId":3}'
expect_status 200
expect_json '.status' 'pending' 'Статус заявки'
REQUEST_ID="$(printf '%s' "$RESP" | jq -r '.id')"
call GET /api/friend-requests/incoming 3
expect_status 200
expect_json '.requests | length' '1' 'Входящие заявки U3'
expect_json '.requests[0].senderId' '2' 'Отправитель заявки'
call GET /api/friend-requests/incoming 2
expect_status 200
expect_json '.requests | length' '0' 'Входящие заявки U2'
pass "4-5. Отправка заявки и просмотр входящих"

# 8. Запрещённое действие и встречная заявка (пока заявка открыта)
call POST "/api/friend-requests/$REQUEST_ID/accept" 4
expect_status 403
call POST /api/friend-requests 3 '{"receiverId":2}'
expect_status 409
call POST /api/friend-requests 2 '{"receiverId":3}'
expect_status 200
expect_json '.id' "$REQUEST_ID" 'Повторная заявка вернула тот же ID'
pass "8. Запрещённое действие и встречная заявка"

# 6. Принятие заявки
call POST "/api/friend-requests/$REQUEST_ID/accept" 3
expect_status 200
expect_json '.status' 'accepted' 'Статус после принятия'
call GET /api/me/friends 2
expect_status 200
expect_json '.friends | length' '1' 'Друзья U2'
expect_json '.friends[0].id' '3' 'Друг U2'
call GET /api/me/friends 3
expect_status 200
expect_json '.friends[0].id' '2' 'Друг U3'
call POST "/api/friend-requests/$REQUEST_ID/accept" 3
expect_status 200
call GET /api/me/friends 2
expect_json '.friends | length' '1' 'Повторное принятие не создаёт дубль'
pass "6. Принятие заявки"

# 9. Повторное получение списка друзей
FRIENDS_BEFORE="$RESP"
call GET /api/me/friends 2
[ "$RESP" = "$FRIENDS_BEFORE" ] || fail "Список друзей изменился без операций"
pass "9. Получение списка друзей"

# 7. Отклонение заявки
call POST /api/friend-requests 2 '{"receiverId":4}'
expect_status 200
REJECT_ID="$(printf '%s' "$RESP" | jq -r '.id')"
call POST "/api/friend-requests/$REJECT_ID/reject" 4
expect_status 200
expect_json '.status' 'rejected' 'Статус после отклонения'
call GET /api/me/friends 2
expect_json '.friends | length' '1' 'Отклонение не создало дружбу с U4'
call POST /api/friend-requests 2 '{"receiverId":4}'
expect_status 200
NEW_REJECT_ID="$(printf '%s' "$RESP" | jq -r '.id')"
[ "$NEW_REJECT_ID" != "$REJECT_ID" ] || fail "После отклонения не создалась новая заявка"
pass "7. Отклонение заявки"

# 10. Регистрация без кода и дубликат логина
call POST /api/users/register "" '{"login":"user_nocode"}'
expect_status 200
expect_json '.referrerId' 'null' 'Пригласивший отсутствует'
call POST /api/users/register "" '{"login":"user_nocode"}'
expect_status 409
pass "10. Регистрация без кода и конфликт логина"

# 11. Список приглашённых
call GET /api/me/invited 1
expect_status 200
expect_json '.count' '1' 'Количество приглашённых U1'
call GET /api/me/invited 2
expect_status 200
expect_json '.count' '0' 'Количество приглашённых U2'
pass "11. Список приглашённых"

# 12. Удаление друга и сохранение реферальной связи
call POST /api/friend-requests 6 '{"receiverId":1}'
expect_status 200
U6_FRIEND_REQUEST="$(printf '%s' "$RESP" | jq -r '.id')"
call POST "/api/friend-requests/$U6_FRIEND_REQUEST/accept" 1
expect_status 200
call DELETE /api/me/friends/1 6
expect_status 204
call DELETE /api/me/friends/1 6
expect_status 204
call GET /api/me/friends 6
expect_json '.friends | length' '0' 'Друзья U6 после удаления'
call GET /api/me/friends 1
expect_json '.friends | length' '0' 'Друзья U1 после удаления'
call GET /api/me/invited 1
expect_json '.count' '1' 'Реферальная связь сохранилась после удаления дружбы'
pass "12. Удаление друга с сохранением приглашения"

# Дополнительные операции: исходящие и отмена
call POST /api/friend-requests 2 '{"receiverId":5}'
expect_status 200
CANCEL_ID="$(printf '%s' "$RESP" | jq -r '.id')"
call POST "/api/friend-requests/$CANCEL_ID/cancel" 2
expect_status 200
expect_json '.status' 'cancelled' 'Статус после отмены'
call GET /api/friend-requests/outgoing 2
expect_status 200
expect_json "[.requests[] | select(.status == \"cancelled\")] | length" '1' 'Исходящие заявки содержат отменённую'
call POST /api/friend-requests 2 '{"receiverId":5}'
expect_status 200
pass "Дополнительно. Исходящие заявки и отмена"

# 13. Сохранение данных после перезапуска
stop_server
start_server
call GET /api/me/referral-code 1
expect_status 200
expect_json '.referralCode' 'DEMO0001' 'Код U1 после перезапуска'
call GET /api/me/referral-code 6
expect_status 200
expect_json '.referralCode' "$U6_CODE" 'Код U6 после перезапуска'
call GET /api/me/invited 1
expect_status 200
expect_json '.count' '1' 'Приглашения сохранились'
call GET /api/me/friends 2
expect_status 200
expect_json '.friends[0].id' '3' 'Дружба сохранилась после перезапуска'
call GET /api/me/friends 6
expect_status 200
expect_json '.friends | length' '0' 'Удалённая дружба не восстановилась'
pass "13. Сохранение данных после перезапуска"

echo "Все сценарии пройдены успешно."
