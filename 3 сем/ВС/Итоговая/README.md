# Сервис потоковой аналитики

Учебный сервис на Go: принимает потоковые измерения CPU/RPS, рассчитывает
прогноз CPU как среднее предыдущих 50 событий и z-score относительно этого же
окна. После 10 наблюдений значение с `|z| > 2` считается аномалией. При нулевой
дисперсии отклонение от константы также помечается аномалией. `rps` — поле
входного события; пропускная способность сервиса рассчитывается по счётчику
Prometheus, а не по этому полю.

Запись последнего результата в Redis выполняется асинхронно через ограниченную
очередь. При переполнении или недоступности Redis запрос аналитики продолжает
обрабатываться, а `stream_cache_errors_total` растёт. Это кэш с TTL 5 минут,
не надёжная очередь и не долговременное хранилище. Аналитическое окно
находится в памяти **каждой реплики отдельно**; при масштабировании оно не
является общим и теряется при перезапуске. Порядок в нём — порядок обработки
запросов репликой, а не порядок timestamp. Для учебного сценария это важно.

## Запуск в WSL

Нужны Go 1.24+, Docker с Compose и доступ в интернет. Для Kubernetes также нужны
kind и kubectl. На машине автора Go установлен в `~/.local/opt/go/bin`,
kind и kubectl — в `~/.local/bin`.

```bash
export PATH="$HOME/.local/opt/go/bin:$HOME/.local/bin:$PATH"
go test -v ./...
CGO_ENABLED=1 go test -race ./...
docker compose up -d --build
curl http://localhost:8080/healthz
curl -s http://localhost:8080/analyze -H 'Content-Type: application/json' \
  -d '{"timestamp":"2026-01-01T00:00:00Z","cpu":50,"rps":500}'
curl -s http://localhost:8080/metrics | grep '^stream_'
```

Если настройки WSL ссылаются на отсутствующий `docker-credential-desktop.exe`,
вместо команды Compose используйте `bash scripts/compose-check.sh`: скрипт
выделяет отдельный временный `DOCKER_CONFIG`, не изменяя пользовательские
учётные данные. Для частного реестра потребуются отдельные настройки доступа.

Prometheus: `http://localhost:9090`, Grafana: `http://localhost:3000`
(логин/пароль `admin/admin`), Alertmanager: `http://localhost:9093`.
Дашборды Grafana создаются автоматически. Оповещение срабатывает, когда число
аномалий за минуту больше 5. Получатель Alertmanager учебный, без внешнего
канала доставки. P95 на дашборде — приближение по корзинам гистограммы
Prometheus, а не точный перцентиль измерений клиента. Дашборд масштабирования
показывает число доступных целей Prometheus и CPU процессов; это не прямое
измерение желаемого числа реплик HPA.

## Kubernetes (kind)

```bash
kind create cluster --name stream-lab --wait 180s
bash k8s/addons.sh                  # metrics-server и ingress-nginx
docker build -t stream-service:local .
kind load docker-image stream-service:local --name stream-lab
bash k8s/deploy.sh
kubectl rollout status deployment/stream-service
kubectl get pods,svc,hpa,ingress
kubectl -n ingress-nginx port-forward svc/ingress-nginx-controller 18080:80
# В другом терминале: curl http://localhost:18080/metrics
```

Сервис имеет две начальные реплики, HPA 2–5 и CPU-цель 70% от запроса 100m.
Prometheus находит отдельные реплики через headless DNS. Redis, Grafana,
Prometheus и Alertmanager развёрнуты декларативными манифестами, без Helm.
Для интерфейсов: `kubectl port-forward svc/grafana 13000:3000` и
`kubectl port-forward svc/prometheus 19090:9090`.

## Нагрузочный тест

Вместо Locust используется включённый Go-генератор с открытым расписанием:
он независимо задаёт интенсивность и учитывает потери очереди, ошибки,
фактический RPS и HTTP p50/p95/p99. Это не утверждение о результатах Locust.

```bash
go run ./cmd/load -url http://localhost:18080/analyze -rate 500 -duration 5m
go run ./cmd/load -url http://localhost:18080/analyze -rate 1000 -duration 1m
```

`scheduled`, `dropped`, `errors` и `achieved_rps` нужно рассматривать вместе;
длительность включает слив очереди. Задержка измеряется от начала HTTP-запроса,
без ожидания в очереди генератора. Синтетическая проверка точности использует
допуск ±10% от фактического CPU и не является оценкой на реальных данных.
Результаты конкретного запуска и команды представлены в `evidence/` и отчёте.

## Материалы защиты

`Презентация.pptx` содержит 10 слайдов. `Отчёт.pdf` — 10 страниц A4,
исходник — `Отчёт.docx`. Логи успешного Kubernetes-теста и двух неуспешных
повторных прогонов при остановленном сервисе сохранены раздельно в `evidence/`.
Генерация черновиков: `bash scripts/build-documents.sh` после установки
LibreOffice, Python-библиотек и доступного Times New Roman. Скрипт создаёт
файлы в `~/.local/share/stream-deliverables`, не переписывая исходный отчёт.

## Безопасность

Конфигурация предназначена только для локальной лаборатории: нет TLS и
аутентификации API/Redis, Grafana использует демонстрационный пароль, а
`ENABLE_PPROF=true` в Compose и Kubernetes открывает отладочные эндпоинты
(Ingress публикует только `/metrics` и `/analyze`). Для production
необходимы аутентификация, TLS, секреты, сетевые политики, надёжное хранилище
и закрытие pprof. Не публикуйте демонстрационный стек в интернет.
