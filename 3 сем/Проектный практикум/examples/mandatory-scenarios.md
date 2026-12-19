# Примеры HTTP-запросов и ответов

Ниже приведены фактические запросы и ответы сервиса, запущенного на
`http://localhost:8080` с демонстрационной БД (`user1..user5`, коды `DEMO0001..DEMO0005`).
Сгенерированные коды новых пользователей (`UJB3PB91`, `JJN3KVBB`) в вашем запуске
будут другими, остальная структура ответов совпадает.

Для чистого воспроизведения удалите файл БД и запустите сервис:

```bash
java -jar target/referral-friends-service.jar --seed-demo --db=data/demo.db --port=8080
```

## 1. Получение реферального кода

```bash
curl -sS -X GET 'http://localhost:8080/api/me/referral-code' \
  -H 'X-User-Id: 1'
```

```json
{
  "userId": 1,
  "referralCode": "DEMO0001"
}
```

HTTP `200`. Повторный запрос возвращает тот же код.

## 2. Регистрация по действительному коду

```bash
curl -sS -X POST 'http://localhost:8080/api/users/register' \
  -H 'Content-Type: application/json' \
  -d '{"login":"user6","referralCode":"DEMO0001"}'
```

```json
{
  "id": 6,
  "login": "user6",
  "referralCode": "UJB3PB91",
  "referrerId": 1
}
```

HTTP `200`. Код из реферальной ссылки обрабатывается так же:

```bash
curl -sS -X POST 'http://localhost:8080/api/users/register?ref=DEMO0001' \
  -H 'Content-Type: application/json' \
  -d '{"login":"user_via_link"}'
```

Список приглашённых U1 и U2:

```bash
curl -sS -X GET 'http://localhost:8080/api/me/invited' -H 'X-User-Id: 1'
# {"invited":[{"id":6,"login":"user6"}],"count":1}

curl -sS -X GET 'http://localhost:8080/api/me/invited' -H 'X-User-Id: 2'
# {"invited":[],"count":0}
```

Списки друзей U1 и U6 пусты: `GET /api/me/friends` с `X-User-Id: 1` и `X-User-Id: 6`
возвращает `{"friends":[]}`.

## 3. Регистрация с неизвестным кодом

```bash
curl -sS -X POST 'http://localhost:8080/api/users/register' \
  -H 'Content-Type: application/json' \
  -d '{"login":"user_bad","referralCode":"ZZZZ9999"}'
```

```json
{
  "status": 400,
  "code": "UNKNOWN_REFERRAL_CODE",
  "message": "Реферальный код не найден: ZZZZ9999"
}
```

HTTP `400`. Пользователь не создан, число приглашённых U1 остаётся `1`, потому что
пользователь и реферальная связь создаются в одной транзакции.

## 4. Отправка заявки в друзья

```bash
curl -sS -X POST 'http://localhost:8080/api/friend-requests' \
  -H 'X-User-Id: 2' \
  -H 'Content-Type: application/json' \
  -d '{"receiverId":3}'
```

```json
{
  "id": 1,
  "senderId": 2,
  "receiverId": 3,
  "status": "pending"
}
```

HTTP `200`. Повторная отправка той же заявки возвращает тот же `id: 1` и `200`.
Заявка самому себе — `400 SELF_REQUEST`, несуществующий получатель — `404 USER_NOT_FOUND`.

## 5. Получение входящих заявок

```bash
curl -sS -X GET 'http://localhost:8080/api/friend-requests/incoming' \
  -H 'X-User-Id: 3'
```

```json
{
  "requests": [
    {
      "id": 1,
      "senderId": 2,
      "status": "pending"
    }
  ]
}
```

У U2 входящих нет: `X-User-Id: 2` возвращает `{"requests":[]}`. Просмотр возможен
только своих заявок, так как список строится по `X-User-Id`.

## 6. Принятие заявки

```bash
curl -sS -X POST 'http://localhost:8080/api/friend-requests/1/accept' \
  -H 'X-User-Id: 3'
```

```json
{
  "id": 1,
  "senderId": 2,
  "receiverId": 3,
  "status": "accepted"
}
```

HTTP `200`. Списки друзей:

```bash
curl -sS -X GET 'http://localhost:8080/api/me/friends' -H 'X-User-Id: 2'
# {"friends":[{"id":3,"login":"user3"}]}

curl -sS -X GET 'http://localhost:8080/api/me/friends' -H 'X-User-Id: 3'
# {"friends":[{"id":2,"login":"user2"}]}
```

Повторный `accept` той же заявки возвращает `200 accepted`, но вторую дружбу не создаёт.

## 7. Отклонение заявки

Для отдельного исходного состояния нужна открытая заявка. В демонстрации:

```bash
curl -sS -X POST 'http://localhost:8080/api/friend-requests' \
  -H 'X-User-Id: 2' -H 'Content-Type: application/json' -d '{"receiverId":4}'
# HTTP 200: {"id":2,"senderId":2,"receiverId":4,"status":"pending"}

curl -sS -X POST 'http://localhost:8080/api/friend-requests/2/reject' \
  -H 'X-User-Id: 4'
```

```json
{
  "id": 2,
  "senderId": 2,
  "receiverId": 4,
  "status": "rejected"
}
```

HTTP `200`. Дружба с U4 не создаётся. U2 может отправить новую заявку U4 — она
получает новый `id: 3`. Повторный `reject` возвращает `200 rejected`.
Попытки сменить решение дают `409 INVALID_REQUEST_STATE`:

```bash
curl -sS -X POST 'http://localhost:8080/api/friend-requests/2/accept' -H 'X-User-Id: 4'
# HTTP 409: "Нельзя принять заявку в статусе rejected"

curl -sS -X POST 'http://localhost:8080/api/friend-requests/1/reject' -H 'X-User-Id: 3'
# HTTP 409: "Нельзя отклонить заявку в статусе accepted"
```

## 8. Запрещённое действие и встречная заявка

Пока заявка `id: 1` была открыта:

```bash
curl -sS -X POST 'http://localhost:8080/api/friend-requests/1/accept' -H 'X-User-Id: 4'
```

```json
{
  "status": 403,
  "code": "FORBIDDEN",
  "message": "Принять заявку может только её получатель"
}
```

HTTP `403`. Встречная заявка при открытой U2 → U3:

```bash
curl -sS -X POST 'http://localhost:8080/api/friend-requests' \
  -H 'X-User-Id: 3' -H 'Content-Type: application/json' -d '{"receiverId":2}'
```

```json
{
  "status": 409,
  "code": "REVERSE_REQUEST_EXISTS",
  "message": "У другого пользователя уже есть открытая встречная заявка"
}
```

HTTP `409`. Без заголовка `X-User-Id` защищённые операции возвращают `401 UNAUTHORIZED`.

## 9. Получение списка друзей

После принятия заявки U2 и U3:

```bash
curl -sS -X GET 'http://localhost:8080/api/me/friends' -H 'X-User-Id: 2'
# HTTP 200: {"friends":[{"id":3,"login":"user3"}]}

curl -sS -X GET 'http://localhost:8080/api/me/friends' -H 'X-User-Id: 2'
# HTTP 200: {"friends":[{"id":3,"login":"user3"}]}
```

Повторный запрос возвращает те же сведения.

## 10. Регистрация без кода

```bash
curl -sS -X POST 'http://localhost:8080/api/users/register' \
  -H 'Content-Type: application/json' \
  -d '{"login":"user7"}'
```

```json
{
  "id": 7,
  "login": "user7",
  "referralCode": "JJN3KVBB",
  "referrerId": null
}
```

HTTP `200`. Повторная регистрация с тем же логином:

```bash
curl -sS -X POST 'http://localhost:8080/api/users/register' \
  -H 'Content-Type: application/json' \
  -d '{"login":"user7"}'
```

```json
{
  "status": 409,
  "code": "LOGIN_ALREADY_EXISTS",
  "message": "Пользователь с логином 'user7' уже существует"
}
```

HTTP `409`.

## 11. Список приглашённых

```bash
curl -sS -X GET 'http://localhost:8080/api/me/invited' -H 'X-User-Id: 1'
```

```json
{
  "invited": [
    {
      "id": 6,
      "login": "user6"
    }
  ],
  "count": 1
}
```

У U2: `{"invited":[],"count":0}`.

## 12. Удаление друга с сохранением приглашения

U6 и U1 становятся друзьями:

```bash
curl -sS -X POST 'http://localhost:8080/api/friend-requests' \
  -H 'X-User-Id: 6' -H 'Content-Type: application/json' -d '{"receiverId":1}'
# HTTP 200: {"id":4,"senderId":6,"receiverId":1,"status":"pending"}

curl -sS -X POST 'http://localhost:8080/api/friend-requests/4/accept' -H 'X-User-Id: 1'
# HTTP 200: {"id":4,"senderId":6,"receiverId":1,"status":"accepted"}
```

U6 дважды удаляет U1:

```bash
curl -sS -X DELETE 'http://localhost:8080/api/me/friends/1' -H 'X-User-Id: 6'
# HTTP 204, пустое тело

curl -sS -X DELETE 'http://localhost:8080/api/me/friends/1' -H 'X-User-Id: 6'
# HTTP 204, пустое тело
```

Списки друзей обоих пусты, но приглашение сохранилось:

```bash
curl -sS -X GET 'http://localhost:8080/api/me/friends' -H 'X-User-Id: 6'
# {"friends":[]}

curl -sS -X GET 'http://localhost:8080/api/me/invited' -H 'X-User-Id: 1'
# {"invited":[{"id":6,"login":"user6"}],"count":1}
```

Повторное принятие заявки `id: 4` возвращает `200 accepted`, но удалённую дружбу
не восстанавливает: у U6 список друзей остаётся пустым.

## 13. Повторные операции и сохранение данных после перезапуска

Проверяются:

* повторная открытая заявка U2 → U3 возвращает тот же ID и `200`;
* повторное принятие не создаёт вторую дружбу;
* открытая заявка U4 → U5 создаётся перед перезапуском:

```bash
curl -sS -X POST 'http://localhost:8080/api/friend-requests' \
  -H 'X-User-Id: 4' -H 'Content-Type: application/json' -d '{"receiverId":5}'
# HTTP 200: {"id":5,"senderId":4,"receiverId":5,"status":"pending"}
```

Остановить процесс и запустить снова с тем же `--db`:

```bash
java -jar target/referral-friends-service.jar --db=data/demo.db --port=8080
```

После перезапуска:

```bash
curl -sS -X GET 'http://localhost:8080/api/me/referral-code' -H 'X-User-Id: 6'
# {"userId":6,"referralCode":"UJB3PB91"}

curl -sS -X GET 'http://localhost:8080/api/me/invited' -H 'X-User-Id: 1'
# {"invited":[{"id":6,"login":"user6"}],"count":1}

curl -sS -X GET 'http://localhost:8080/api/friend-requests/incoming' -H 'X-User-Id: 5'
# {"requests":[{"id":5,"senderId":4,"status":"pending"}]}

curl -sS -X GET 'http://localhost:8080/api/me/friends' -H 'X-User-Id: 2'
# {"friends":[{"id":3,"login":"user3"}]}

curl -sS -X GET 'http://localhost:8080/api/friend-requests/outgoing' -H 'X-User-Id: 2'
# {"requests":[
#   {"id":1,"receiverId":3,"status":"accepted"},
#   {"id":2,"receiverId":4,"status":"rejected"},
#   {"id":3,"receiverId":4,"status":"pending"}
# ]}
```

## Дополнительные операции

### Исходящие заявки и отмена

```bash
# U2 отправляет заявку U4 (id 2), затем отменяет её
curl -sS -X POST 'http://localhost:8080/api/friend-requests' \
  -H 'X-User-Id: 2' -H 'Content-Type: application/json' -d '{"receiverId":4}'
# HTTP 200: {"id":2,"senderId":2,"receiverId":4,"status":"pending"}

curl -sS -X POST 'http://localhost:8080/api/friend-requests/2/cancel' -H 'X-User-Id: 2'
# HTTP 200: {"id":2,"senderId":2,"receiverId":4,"status":"cancelled"}

curl -sS -X GET 'http://localhost:8080/api/friend-requests/outgoing' -H 'X-User-Id: 2'
# {"requests":[
#   {"id":1,"receiverId":3,"status":"pending"},
#   {"id":2,"receiverId":4,"status":"cancelled"}
# ]}
```

После отмены можно отправить новую заявку U4 — она получает новый ID.
Отменить чужую заявку нельзя: `403 FORBIDDEN`.

### Одновременные встречные заявки

Запуск двух запросов одновременно на чистой БД с пользователями U2..U5:

```bash
curl -sS -o /tmp/r1.json -w 'HTTP %{http_code}\n' -X POST \
  'http://localhost:8080/api/friend-requests' \
  -H 'X-User-Id: 3' -H 'Content-Type: application/json' -d '{"receiverId":5}' &

curl -sS -o /tmp/r2.json -w 'HTTP %{http_code}\n' -X POST \
  'http://localhost:8080/api/friend-requests' \
  -H 'X-User-Id: 5' -H 'Content-Type: application/json' -d '{"receiverId":3}' &
wait
```

Фактический результат одного из запусков:

```
Поток U3 -> U5: HTTP 409
{
  "status": 409,
  "code": "REVERSE_REQUEST_EXISTS",
  "message": "У другого пользователя уже есть открытая встречная заявка"
}
Поток U5 -> U3: HTTP 200
{
  "id": 4,
  "senderId": 5,
  "receiverId": 3,
  "status": "pending"
}
```

В результате между парой создаётся ровно одна открытая заявка; дубликатов нет.
