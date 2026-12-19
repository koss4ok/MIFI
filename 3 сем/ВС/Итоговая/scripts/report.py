#!/usr/bin/env python3
"""Create the Word report from actual saved test output and captured screenshots."""
from pathlib import Path
import re
from statistics import mean

from docx import Document
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml.ns import qn
from docx.shared import Cm, Pt, RGBColor

root = Path(__file__).resolve().parent.parent
e = root / "evidence"
doc = Document()
section = doc.sections[0]
section.top_margin = section.bottom_margin = Cm(2)
section.left_margin, section.right_margin = Cm(2.5), Cm(2)
for name in ("Normal", "Title", "Heading 1", "Heading 2", "Caption"):
    style = doc.styles[name]
    style.font.name = "Times New Roman"
    style.font.color.rgb = RGBColor(0, 0, 0)
    style.font.size = Pt(14 if name == "Title" else 12)
    style._element.rPr.rFonts.set(qn("w:eastAsia"), "Times New Roman")
doc.styles["Normal"].paragraph_format.line_spacing = 1.15

def para(text):
    doc.add_paragraph(text)

def heading(text):
    doc.add_heading(text, level=1)

def read(name):
    p = e / name
    return p.read_text(encoding="utf-8", errors="replace") if p.exists() else ""

def image(name, caption):
    p = e / "screenshots" / name
    if p.exists():
        doc.add_picture(str(p), width=Cm(15.5))
        cap = doc.add_paragraph(caption, style="Caption")
        cap.alignment = WD_ALIGN_PARAGRAPH.CENTER
    else:
        para("Снимок отсутствует: " + caption)

def bench(name):
    values = [float(v) for v in re.findall(r"([\d.]+)\s+ns/op", read(name))]
    return f"{mean(values):.2f}" if values else "нет данных"

def last_line(name, prefix):
    return next((x for x in reversed(read(name).splitlines()) if x.startswith(prefix)), "Нет данных.")

title = doc.add_paragraph()
title.alignment = WD_ALIGN_PARAGRAPH.CENTER
run = title.add_run("ОТЧЁТ\nРазработка сервиса обработки потоковых данных")
run.bold = True
run.font.name = "Times New Roman"
run.font.size = Pt(16)
para("Среда выполнения: Ubuntu в WSL 2, Go, Docker и локальный Kubernetes kind. "
     "Приведены фактически полученные результаты; исходные журналы и скрипты находятся рядом с проектом в каталоге evidence и scripts.")

heading("1. Цель и архитектура")
para("Разработан HTTP-сервис на Go для приёма событий с временем, CPU и RPS. "
     "Запросы передаются через канал в горутину аналитики. Прогноз CPU — среднее предыдущих 50 событий; "
     "аномалия определяется по |z-score| > 2 после прогрева 10 событиями. "
     "Расчёт выполняется до включения текущей точки в окно. Redis хранит последний результат с TTL 5 минут.")
para("Запись в Redis асинхронная и ограничена размером очереди. Ошибки и отброшенные обновления "
     "учитываются метрикой. Каждая реплика имеет собственное окно в памяти: это учебное ограничение, "
     "не распределённое общее состояние и не гарантия долговременного хранения.")

heading("2. Проверка аналитики")
quality = next((x.strip() for x in read("tests-optimized.txt").splitlines() if "accuracy" in x), "Результат отсутствует.")
para("Синтетическая проверка использует допуск ±10% от текущего CPU. Получено: " + quality)
para("Дополнительно проверены граничные условия окна, некорректные HTTP-запросы, "
     "совпадение оптимизированной формулы с эталонным пересчётом на 20 000 точках и тест гонок. "
     "Первая попытка race-теста не выполнилась из-за отсутствия gcc; после установки компилятора тест повторён.")
image("quality.png", "Рисунок 1 — терминал Ubuntu: сохранённые результаты тестов.")

heading("3. Итеративная оптимизация")
para("Итерация 1: среднее и дисперсия каждый раз вычислялись полным проходом по окну. "
     "Итерация 2: при удалении и добавлении значений поддерживаются среднее и центрированный второй момент; "
     "результат сравнен с эталоном. По трём запускам микробенчмарка среднее время составило "
     f"{bench('baseline.txt')} нс/операцию до и {bench('optimized.txt')} нс/операцию после. "
     "Это измерение функции окна, а не HTTP-пропускной способности.")
image("optimization.png", "Рисунок 2 — терминал Ubuntu: результаты до и после оптимизации.")

heading("4. Развёртывание и мониторинг")
para("Собран многостадийный образ Go; в Kubernetes применены Deployment и Service для приложения "
     "и Redis, HPA с границами 2–5 реплик и целью CPU 70%, Ingress nginx, Prometheus, Grafana и Alertmanager. "
     "Использованы декларативные манифесты, не Helm. Prometheus получает метрики отдельных реплик "
     "через headless DNS. Дашборды показывают RPS, p95 задержки, аномалии, прогноз и ошибки Redis. "
     "P95 в Prometheus приблизительный, вычислен по корзинам гистограммы.")
para("Первое применение Ingress завершилось ошибкой доступности webhook, поскольку контроллер ещё запускался. "
     "После готовности контроллера применение повторено; фактическое состояние приведено ниже.")
image("cluster.png", "Рисунок 3 — терминал Ubuntu: состояние ресурсов Kubernetes.")
image("smoke.png", "Проверка API, Redis и метрик: сохранённый вывод команд в терминале.")
image("ingress.png", "Проверка маршрутов Ingress: сохранённый вывод команд в терминале.")
image("grafana.png", "Проверка дашбордов через Grafana API в терминале Ubuntu.")
image("alert.png", "Оповещение в Alertmanager API: сохранённый вывод в терминале.")
image("compose.png", "Проверка запущенных контейнеров Docker Compose в терминале Ubuntu.")

heading("5. Нагрузочные испытания и профилирование")
para("Вместо Locust использован прилагаемый Go-генератор открытой нагрузки. "
     "Он показывает заданное число запросов, ошибки, отброшенные задачи, фактическую интенсивность "
     "и задержки HTTP; ожидание в очереди генератора в задержку не включено. "
     "Измерения проводились через kubectl port-forward на одну реплику, а не через балансировку Ingress; "
     "сетевые накладные расходы port-forward включены в измеренные задержки.")
para("500 RPS: " + last_line("load-500.txt", "target_rps="))
para("1000 RPS: " + last_line("load-1000.txt", "target_rps="))
para("Для наблюдения автомасштабирования во время нагрузки сохранялся вывод kubectl get hpa и deployment. "
     "При тесте 500 RPS наблюдались две реплики; после этапа 1000 RPS журнал зафиксировал "
     "изменение желаемого числа реплик до четырёх и готовность 4/4. Метрики HPA поступают с задержкой. "
     "Сбор CPU-профиля выполнялся через pprof; его вывод сохранён в evidence/profile.txt. "
     "Порог оповещения Prometheus — более 5 аномалий за минуту, получатель Alertmanager локальный, без внешней доставки.")
image("load.png", "Рисунок 4 — терминал Ubuntu: журналы нагрузочных испытаний.")
image("scaling.png", "Рисунок 5 — терминал Ubuntu: выбранные записи журнала HPA.")
image("profile.png", "Рисунок 6 — терминал Ubuntu: результат CPU-профилирования.")

heading("6. Выводы и ограничения")
para("Реализована обработка событий и проверены статистические методы на синтетических данных. "
     "Полученные результаты относятся к данной машине, версии окружения и указанному генератору; "
     "они не являются гарантией производительности или точности на реальных потоках.")
para("Стек учебный: пароль Grafana демонстрационный, API и Redis без аутентификации/TLS, "
     "pprof включён для лаборатории. Перед реальным использованием необходимы защита доступа, "
     "секреты, безопасная сеть и надёжное хранилище. Команды воспроизведения приведены в README.md.")
doc.save(root / "Отчёт.docx")
print("Создан:", root / "Отчёт.docx")
