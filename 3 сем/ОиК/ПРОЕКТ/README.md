# Sentiment API — учебный проект по ОиК

Локальное Java 17 / Spring Boot REST API для демонстрации контейнеризации и оркестрации в Minikube. API возвращает положительную, отрицательную или нейтральную тональность, обслуживается тремя pod-репликами и экспортирует метрики через Spring Boot Actuator + Micrometer Prometheus.

> Важно: «модель» здесь — небольшой прозрачный словарный mock-классификатор, а не обученная нейросеть. 

## Быстрый запуск

Требуются Docker, Minikube, kubectl и `sg`/членство пользователя в группе docker.

```bash
minikube start
minikube status
minikube image build -t sentiment-api:1.0.0 .
minikube addons enable ingress
minikube addons enable metrics-server
kubectl apply -f kubernetes.yaml
kubectl rollout status deployment/sentiment-api -n monitoring
kubectl get pods,svc,ingress,hpa -n monitoring
```

Если Docker CLI пишет о правах на `/var/run/docker.sock`, выполнить команды в shell группы Docker, например `sg docker -c 'minikube image build -t sentiment-api:1.0.0 .'`.

Проверить API через Service:

```bash
kubectl port-forward -n monitoring svc/sentiment-api 8088:80
curl --get --data-urlencode 'text=I love this great service' http://127.0.0.1:8088/api/sentiment
# {"sentiment":"positive","score":1,"model":"lexicon-mock-v1"}
curl --get --data-urlencode 'text=ужасно и плохо' http://127.0.0.1:8088/api/sentiment
# {"sentiment":"negative","score":-1,"model":"lexicon-mock-v1"}
curl --get --data-urlencode 'text=ordinary words' http://127.0.0.1:8088/api/sentiment
# {"sentiment":"neutral","score":0,"model":"lexicon-mock-v1"}
```

Ingress: добавить `$(minikube ip) sentiment.local` в `/etc/hosts`, затем запросить `http://sentiment.local/api/sentiment?text=great`. Для LoadBalancer Service используйте `minikube tunnel` в отдельном терминале; без туннеля Kubernetes оставляет EXTERNAL-IP в состоянии `<pending>`, но ClusterIP и Ingress остаются доступны внутри Minikube.

## Endpoint'ы и метрики

* `GET /api/sentiment?text=...` — JSON с `sentiment`, `score`, `model`.
* `GET /healthz` — liveness/readiness ответ `ok`.
* `GET /actuator/prometheus` — счётчики результатов и uptime в формате Prometheus text exposition.

Dockerfile использует многостадийную сборку, JDK нужен только при компиляции. Runtime — JRE Alpine, приложение запускается без root. Образ проверяется после сборки командой `docker image inspect sentiment-api:1.0.0 --format '{{.Size}}'` (ожидаемо менее 150 MiB).

## Мониторинг

Pod аннотирован для уже развёрнутого Prometheus (`prometheus.io/scrape`), Grafana datasource и monitoring stack из ДЗ 2 переиспользуются. Импортировать `dashboard.json` в Grafana (Dashboards → New → Import) или через API. Панели показывают количество sentiment-ответов, CPU pod'ов, uptime и доступные реплики. HPA требует включённого metrics-server и ресурсных requests.

## Структура

* `src/main/java/ru/mifi/sentiment/SentimentApplication.java` — REST API и лексикон mock-классификатора.
* `pom.xml` — Spring Boot Web, Actuator и Micrometer Prometheus.
* `Dockerfile` — multi-stage Maven/JDK build и компактный JRE runtime.
* `kubernetes.yaml` — Deployment (3), LoadBalancer Service, Ingress, CPU HPA.
* `dashboard.json` — Grafana dashboard.
* `report/` — аналитический отчёт по трём статьям arXiv.
* `evidence/` — скриншоты текущего проекта и повторно используемые доказательства из отчётов ДЗ.

Результаты и ограничения описаны в аналитическом отчёте; screenshots показывают фактические состояния среды на момент выполнения.

## Скрипты и проверка

```bash
./scripts/build-deploy.sh
./scripts/smoke-test.sh
```

При финальной проверке все 3 pod были Ready; Prometheus показывал `up=1` для каждого; HPA получал метрики CPU; Ingress имел адрес Minikube `192.168.49.2`; итоговый Spring Boot runtime image в containerd — около 94 MB. Тип LoadBalancer создан, его внешний IP локально остаётся `<pending>` без запущенного `minikube tunnel`.

Презентация: [`presentation.pptx`](report/presentation.pptx) · [`presentation.pdf`](report/presentation.pdf).

Полный альбом всех доказательств: [`screenshots.pdf`](evidence/screenshots.pdf).

