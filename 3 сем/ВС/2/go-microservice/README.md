# Go-микросервис

CRUD пользователей, асинхронный журнал событий, ограничение частоты, Prometheus и экспорт снимка в MinIO. Требуется Docker с Compose; локальная сборка — Go 1.22+.

## Запуск в WSL

В Ubuntu/WSL откройте каталог проекта и выполните:

```bash
docker compose up -d --build
docker compose ps
curl -s http://localhost:8080/api/users
```

Если в конкретной WSL отсутствует плагин Compose или сломан `docker-credential-desktop.exe`, выполните `bash install-compose.sh`, затем используйте `bash docker-wsl.sh compose up -d --build` и `bash docker-wsl.sh compose ps`. Скрипт установки сохраняет Compose v2 для Linux x86-64 в отдельном пользовательском кэше, а `docker-wsl.sh` изолирует настройки Docker. Старый docker-compose v1 несовместим с некоторыми версиями Docker. Для MinIO используется публичный образ Chainguard, закреплённый по digest: образы `minio/minio` и `minio/mc` больше не доступны на Docker Hub.

Создание, чтение, обновление и удаление:

```bash
curl -i -X POST http://localhost:8080/api/users -H 'Content-Type: application/json' -d '{"name":"Анна","email":"anna@example.com"}'
curl -i http://localhost:8080/api/users/1
curl -i -X PUT http://localhost:8080/api/users/1 -H 'Content-Type: application/json' -d '{"name":"Анна Петрова","email":"anna@example.com"}'
curl -i -X DELETE http://localhost:8080/api/users/1
curl -s http://localhost:8080/metrics
```

Снимок пользователей в MinIO (сначала создайте пользователя):

```bash
curl -i -X POST http://localhost:8080/api/backups/users
curl -i http://localhost:8080/api/backups/users
docker compose logs app
```

Консоль MinIO: <http://localhost:9001>, логин и пароль `minioadmin`. Эти данные предназначены только для локального примера. Порт 9000 — S3 API. После `docker compose down` том MinIO сохраняется. Сам CRUD хранится только в памяти, снимок не восстанавливается автоматически. При чтении снимки размером свыше 10 МиБ отклоняются.

## Проверка

```bash
go test ./...
go test -race ./...
go build ./...
```

Если Go не установлен, `bash setup.sh` запускает форматирование, `go mod tidy` и тесты внутри Go-контейнера, изменяя при этом файлы проекта. Для race-теста нужен Go с поддержкой CGO и C-компилятор.

Установите wrk в WSL либо запустите его в отдельном контейнере, после чего выполните точную команду задания:

```bash
wrk -t12 -c500 -d60s http://localhost:8080/api/users
```

Сохраните полный вывод и сделайте реальный скриншот терминала. Покажите также `docker compose ps`, чтобы было видно, что сервис работает в Docker. Проверяйте и socket errors, и число ответов не 2xx/3xx. Встроенный ограничитель 1000 запросов/с при большой нагрузке закономерно возвращает 429; гарантировать требуемые 0 ошибок для неограниченного wrk нельзя. Подробности — в `ОТЧЁТ.md`.

В WSL можно также использовать `bash load-test.sh`: он запускает `wrk` в контейнере с сетью host и сохраняет исходный вывод в `results/wrk.txt`. Это Linux-сеть Docker daemon, поэтому способ предполагает, что daemon и клиент теста находятся в одном Linux-окружении. Скрипт `capture-load.ps1` запускается в отдельном видимом окне PowerShell в Windows, выполняет тот же тест в WSL и сохраняет снимок собственного окна в `screenshots/wrk.png`. Аналогично `capture-smoke.ps1` запускает `smoke-test.sh` для проверки CRUD и MinIO.

Дополнительные пошаговые проверки находятся в `evidence/`. Например, `bash evidence/evidence.sh crud` демонстрирует CRUD, а `bash evidence/evidence.sh minio` проверяет экспорт в отдельном Compose-проекте `microservice-evidence` на порту 18080 со своим томом. Сценарии `build`, `docker`, `validation`, `events`, `metrics`, `rate`, `test` и `race` соответствуют остальным этапам отчёта. Для их запуска предварительно соберите основной образ и установите Compose v2 согласно инструкции выше.

## Метрики

`http_requests_total{method,endpoint,status}` — количество ответов, включая ошибки; RPS можно получить запросом `sum(rate(http_requests_total[1m]))`. `http_request_duration_seconds` — гистограмма времени обработки; пример p95: `histogram_quantile(0.95, sum by (le) (rate(http_request_duration_seconds_bucket[5m])))`. Метрики доступны на `/metrics` и не подвергаются rate limiting.

## Настройки

`ADDR` (по умолчанию `:8080`), `S3_ENDPOINT` (host:port без схемы), `S3_ACCESS_KEY`, `S3_SECRET_KEY`, `S3_BUCKET` (по умолчанию `users-backup`), `S3_SECURE` (`true`/`false`). Без `S3_ENDPOINT` CRUD работает, а экспорт возвращает 503. Bucket должен существовать; Compose создаёт его автоматически. Доступ к API и MinIO в примере не защищён аутентификацией: не публикуйте сервис в интернете без доработки.
