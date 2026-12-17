# REST API

Базовый URL: `http://localhost:8080` (порт настраивается через `--port` или `PORT`).
Все тела запросов и ответов — JSON в UTF-8.

## Идентификация

Для защищённых операций используется заголовок:

```
X-User-Id: <числовой ID пользователя>
```

Отсутствующий/некорректный/несуществующий ID → `401 UNAUTHORIZED`.
Существующий пользователь без прав на объект → `403 FORBIDDEN`.

## Сводка маршрутов

| Операция | Метод и путь | Заголовок `X-User-Id` | Успешный ответ |
|---|---|---|---|
| Регистрация без приглашения / по коду | `POST /api/users/register` | нет | `200` — ID, логин, личный код, `referrerId` |
| Получить свой реферальный код | `GET /api/me/referral-code` | да | `200` — постоянный код |
| Список приглашённых | `GET /api/me/invited` | да | `200` — список и количество |
| Отправить заявку в друзья | `POST /api/friend-requests` | да | `200` — ID и статус `pending` |
| Входящие заявки | `GET /api/friend-requests/incoming` | да | `200` — список `pending` |
| Исходящие заявки (доп.) | `GET /api/friend-requests/outgoing` | да | `200` — список со статусами |
| Принять заявку | `POST /api/friend-requests/{id}/accept` | да | `200` — статус `accepted` |
| Отклонить заявку | `POST /api/friend-requests/{id}/reject` | да | `200` — статус `rejected` |
| Отменить заявку (доп.) | `POST /api/friend-requests/{id}/cancel` | да | `200` — статус `cancelled` |
| Список друзей | `GET /api/me/friends` | да | `200` — ID и логины |
| Удалить из друзей | `DELETE /api/me/friends/{friendId}` | да | `204` без тела |
| Проверка состояния | `GET /health` | нет | `200` — `{"status":"ok"}` |

## Формат ошибок

Все ошибки возвращаются в одном формате:

```json
{
  "status": 400,
  "code": "UNKNOWN_REFERRAL_CODE",
  "message": "Реферальный код не найден: ZZZZ9999"
}
```

| HTTP | Типичные коды | Когда возникает |
|---|---|---|
| `400` | `BAD_REQUEST`, `INVALID_LOGIN`, `UNKNOWN_REFERRAL_CODE`, `SELF_REQUEST`, `INVALID_FRIEND_ID` | невалидный JSON/поля, неизвестный код, заявка себе, удаление себя |
| `401` | `UNAUTHORIZED` | нет/некорректен/неизвестен `X-User-Id` в защищённой операции |
| `403` | `FORBIDDEN` | пользователь существует, но не получатель/не отправитель заявки |
| `404` | `NOT_FOUND`, `USER_NOT_FOUND`, `REQUEST_NOT_FOUND` | неизвестный маршрут, пользователь, заявка или удаляемый друг |
| `405` | `METHOD_NOT_ALLOWED` | известный путь с неподдерживаемым методом |
| `409` | `LOGIN_ALREADY_EXISTS`, `ALREADY_FRIENDS`, `REVERSE_REQUEST_EXISTS`, `INVALID_REQUEST_STATE` | конфликт состояния данных |
| `500` | `INTERNAL_ERROR` | непредвиденная ошибка сервера |

## Регистрация

### `POST /api/users/register`

Создаёт пользователя без приглашения или по реферальному коду. Реферальный код можно
передать в теле (`referralCode`) или в query-параметре `ref` (как в ссылке `/join?ref=CODE`);
также поддерживается query-параметр `referralCode`. Если переданы оба разных кода — `400`.

Тело запроса:

```json
{
  "login": "user6",
  "referralCode": "DEMO0001"
}
```

* `login` — обязательная непустая строка до 100 символов (пробелы по краям обрезаются);
* `referralCode` — необязательная строка.

Пример без приглашения:

```bash
curl -sS -X POST http://localhost:8080/api/users/register \
  -H 'Content-Type: application/json' \
  -d '{"login":"user7"}'
```

Ответ `200`:

```json
{
  "id": 7,
  "login": "user7",
  "referralCode": "JJN3KVBB",
  "referrerId": null
}
```

Ответ `200` при регистрации по коду:

```json
{
  "id": 6,
  "login": "user6",
  "referralCode": "UJB3PB91",
  "referrerId": 1
}
```

Пример через ссылочный параметр:

```bash
curl -sS -X POST 'http://localhost:8080/api/users/register?ref=DEMO0001' \
  -H 'Content-Type: application/json' \
  -d '{"login":"user8"}'
```

Поведение и ошибки:

* логин уже занят (в том числе попытка повторно создать существующего пользователя,
  указав его собственный код) → `409 LOGIN_ALREADY_EXISTS`;
* неизвестный реферальный код → `400 UNKNOWN_REFERRAL_CODE`, пользователь и связь
  не создаются;
* пользователь и реферальная связь создаются в одной транзакции;
* личный код нового пользователя — 8 символов `A-Z0-9`, уникален и не меняется.

## Реферальный код

### `GET /api/me/referral-code`

Заголовок: `X-User-Id: 1`.

Ответ `200`:

```json
{
  "userId": 1,
  "referralCode": "DEMO0001"
}
```

Повторный запрос возвращает тот же код.

## Приглашённые

### `GET /api/me/invited`

Заголовок: `X-User-Id: 1`.

Ответ `200`:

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

Список строится только для текущего пользователя из `X-User-Id`.
Удаление из друзей не удаляет запись о приглашении.

## Заявки в друзья

### `POST /api/friend-requests`

Заголовок: `X-User-Id: 2`.

Тело:

```json
{
  "receiverId": 3
}
```

Ответ `200`:

```json
{
  "id": 1,
  "senderId": 2,
  "receiverId": 3,
  "status": "pending"
}
```

Правила:

| Ситуация | Ответ |
|---|---|
| заявка самому себе | `400 SELF_REQUEST` |
| получатель не существует | `404 USER_NOT_FOUND` |
| пользователи уже друзья | `409 ALREADY_FRIENDS` |
| открытая заявка в том же направлении уже есть | `200`, возвращается существующая заявка с тем же ID |
| есть встречная открытая заявка | `409 REVERSE_REQUEST_EXISTS` |
| предыдущая заявка отклонена/отменена | создаётся новая заявка |
| нет поля/некорректный `receiverId` | `400 BAD_REQUEST` |

### `GET /api/friend-requests/incoming`

Заголовок: `X-User-Id: 3`.

Ответ `200` (только заявки в статусе `pending`, адресованные текущему пользователю):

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

### `GET /api/friend-requests/outgoing` (дополнительно)

Заголовок: `X-User-Id: 2`.

Ответ `200` — все отправленные пользователем заявки с их текущими статусами:

```json
{
  "requests": [
    {
      "id": 1,
      "receiverId": 3,
      "status": "accepted"
    },
    {
      "id": 2,
      "receiverId": 4,
      "status": "rejected"
    },
    {
      "id": 3,
      "receiverId": 4,
      "status": "pending"
    }
  ]
}
```

### `POST /api/friend-requests/{id}/accept`

Заголовок: получатель заявки.

Ответ `200`:

```json
{
  "id": 1,
  "senderId": 2,
  "receiverId": 3,
  "status": "accepted"
}
```

* принимает только получатель, иначе `403 FORBIDDEN`;
* заявка не найдена → `404 REQUEST_NOT_FOUND`;
* статус `pending` меняется на `accepted`, создаётся двусторонняя дружба (одна строка);
* повторное принятие уже принятой заявки → `200 accepted`, дубль дружбы не создаётся;
* если дружба была удалена, повторное принятие **не восстанавливает** её;
* попытка принять `rejected`/`cancelled` заявку → `409 INVALID_REQUEST_STATE`.

### `POST /api/friend-requests/{id}/reject`

Заголовок: получатель заявки.

Ответ `200`:

```json
{
  "id": 2,
  "senderId": 2,
  "receiverId": 4,
  "status": "rejected"
}
```

* только получатель, иначе `403`;
* `pending → rejected`, дружба не создаётся, история сохраняется;
* повторный `reject` уже отклонённой заявки → `200 rejected`;
* нельзя отклонить `accepted` или `cancelled` заявку → `409 INVALID_REQUEST_STATE`.

### `POST /api/friend-requests/{id}/cancel` (дополнительно)

Заголовок: отправитель заявки.

Ответ `200`:

```json
{
  "id": 2,
  "senderId": 2,
  "receiverId": 4,
  "status": "cancelled"
}
```

* только отправитель, иначе `403 FORBIDDEN`;
* `pending → cancelled`, после этого можно отправить новую заявку тому же получателю;
* повторная отмена уже отменённой заявки → `200 cancelled`;
* отменить `accepted`/`rejected` заявку нельзя → `409 INVALID_REQUEST_STATE`.

## Друзья

### `GET /api/me/friends`

Заголовок: `X-User-Id: 2`.

Ответ `200`:

```json
{
  "friends": [
    {
      "id": 3,
      "login": "user3"
    }
  ]
}
```

Связь двусторонняя: у пользователя 3 в списке будет пользователь 2.

### `DELETE /api/me/friends/{friendId}`

Заголовок: `X-User-Id: 6`, путь `/api/me/friends/1`.

Ответ `204 No Content` без тела. Удаляет связь для обоих пользователей.
Повторное удаление существующего пользователя, который уже не является другом, также
возвращает `204`. Несуществующий `friendId` → `404 USER_NOT_FOUND`, удаление самого себя → `400 INVALID_FRIEND_ID`.

## Служебное

### `GET /health`

Ответ `200`:

```json
{"status":"ok"}
```
