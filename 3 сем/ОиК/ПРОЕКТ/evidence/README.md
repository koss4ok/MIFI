# Доказательства выполнения

`dz2-evidence-01.png` … `dz2-evidence-18.png` — скриншоты установки Docker, kubectl, Helm и Minikube и первоначального развёртывания Grafana/Prometheus из ранее подготовленного отчёта ДЗ 2. Шаги установки не повторялись.

Остальные унаследованные изображения (`grafana-datasources.png`, `dashboard-4701.png`, `grafana-dashboard-jvm-efk.png`, `jaeger-traces.png`, `alert-rule-*.png`) — готовые скриншоты мониторинга и проверки из отчёта ДЗ 2.

Проектные скриншоты:

* `api-positive-response.png` — живой ответ REST endpoint.
* `grafana-sentiment-dashboard.png` — импортированный dashboard с данными трёх pod.
* `project-runtime.png` — сводка фактической проверки контейнера, Deployment, Ingress, LoadBalancer и HPA.
* `project-source-dockerfile.png`, `project-source-java.png`, `project-source-kubernetes.png` — реальные фрагменты исходников и манифеста.
* `project-source-actuator.png` — конфигурация Spring Boot Actuator и Prometheus.

Подробный текстовый вывод команд проверки записан в `runtime-validation.txt`. Он отражает состояние локального кластера на момент выполнения. В частности, Minikube Ingress и HPA работали; EXTERNAL-IP у LoadBalancer в локальном Minikube остаётся `<pending>`, пока не запущен `minikube tunnel`.

Все 31 изображения также собраны в `screenshots.pdf`; отдельные PNG оставлены для просмотра и повторного использования.
