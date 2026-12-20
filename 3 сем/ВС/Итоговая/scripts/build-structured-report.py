#!/usr/bin/env python3
"""Restructure the user's existing report without modifying it in place."""
from pathlib import Path
from docx import Document
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Pt, RGBColor

root = Path(__file__).resolve().parent.parent
source = Document(root / "Отчёт.docx")
original = [p.text.strip() for p in source.paragraphs if p.text.strip()]

def keep(prefix):
    found = [p for p in original if p.startswith(prefix)]
    if len(found) != 1:
        raise ValueError(f"Не найден единственный абзац исходного отчёта: {prefix!r}")
    return found[0]

out = Path.home() / ".local" / "share" / "stream-deliverables"
out.mkdir(parents=True, exist_ok=True)
doc = Document()
section = doc.sections[0]
section.page_width, section.page_height = Cm(21), Cm(29.7)
section.top_margin = section.bottom_margin = Cm(1.55)
section.left_margin, section.right_margin = Cm(2.2), Cm(1.8)
for name in ("Normal", "Title", "Heading 1", "Heading 2", "Caption"):
    style = doc.styles[name]
    style.font.name = "Times New Roman"
    style.font.color.rgb = RGBColor(0, 0, 0)
    style.font.size = Pt(11 if name in ("Normal", "Caption") else 13)
    style._element.rPr.rFonts.set(qn("w:eastAsia"), "Times New Roman")
normal = doc.styles["Normal"].paragraph_format
normal.space_after = Pt(4)
normal.line_spacing = 1.05
footer = section.footer.paragraphs[0]
footer.alignment = WD_ALIGN_PARAGRAPH.CENTER
field = OxmlElement("w:fldSimple")
field.set(qn("w:instr"), "PAGE")
footer._p.append(field)

def para(text, bold=False):
    p = doc.add_paragraph()
    r = p.add_run(text)
    r.bold = bold
    return p

def heading(text):
    doc.add_heading(text, level=1)

def link(url):
    p = doc.add_paragraph()
    p.paragraph_format.space_after = Pt(2)
    relationship = p.part.relate_to(url, "http://schemas.openxmlformats.org/officeDocument/2006/relationships/hyperlink", is_external=True)
    el = OxmlElement("w:hyperlink")
    el.set(qn("r:id"), relationship)
    run = OxmlElement("w:r")
    rp = OxmlElement("w:rPr")
    fonts = OxmlElement("w:rFonts")
    fonts.set(qn("w:ascii"), "Times New Roman")
    fonts.set(qn("w:hAnsi"), "Times New Roman")
    color = OxmlElement("w:color")
    color.set(qn("w:val"), "000000")
    rp.extend([fonts, color])
    run.append(rp)
    txt = OxmlElement("w:t")
    txt.text = url
    run.append(txt)
    el.append(run)
    p._p.append(el)

for _ in range(5):
    doc.add_paragraph()
p = para(keep("ОТЧЁТ"))
p.alignment = WD_ALIGN_PARAGRAPH.CENTER
for r in p.runs:
    r.bold = True
    r.font.size = Pt(18)
p = para("Go • Redis • Kubernetes • Prometheus • Grafana")
p.alignment = WD_ALIGN_PARAGRAPH.CENTER
p = para("Локальная лабораторная работа")
p.alignment = WD_ALIGN_PARAGRAPH.CENTER
doc.add_page_break()

heading("1. Введение")
para("Цель проекта — разработать и исследовать high-load сервис обработки потоковых данных с лёгкой статистической аналитикой и возможностью автоматического масштабирования. Полноценная ИИ-модель не применялась: используются скользящее среднее и z-score на чистом Go.")
para(keep("Среда выполнения:"))
para("Выбрана локальная среда WSL 2 и kind: она позволяет воспроизводимо проверить Kubernetes и мониторинг без затрат на облако. Minikube, Killercoda и облачный кластер в этом эксперименте не использовались.")
heading("2. Архитектура решения")
para(keep("Разработан HTTP-сервис"))
para(keep("Запись в Redis"))
para("Поток: HTTP POST /analyze → очередь goroutine → окно статистики → JSON-ответ и асинхронная запись в Redis. Ingress направляет запросы в Service и Pod; Prometheus опрашивает отдельные реплики, Grafana строит графики.")
doc.add_page_break()

heading("3. Развёртывание, мониторинг и испытания")
para(keep("Собран многостадийный образ"))
para("Развёртывание: создание локального kind-кластера, установка metrics-server и ingress-nginx, сборка и загрузка образа, применение ConfigMap и манифестов. Образ сервиса — 11 784 818 байт. Третий дашборд показывает число доступных целей Prometheus и CPU процессов; это не прямое значение desiredReplicas HPA.")
para(keep("Синтетическая проверка"))
para(keep("Дополнительно проверены"))
para(keep("Итерация 1:"))
para(keep("Вместо Locust"))
para(keep("500 RPS:"))
para(keep("1000 RPS:"))
para(keep("Для наблюдения автомасштабирования"))
doc.add_page_break()

heading("4. Заключение")
para(keep("Реализована обработка событий"))
para("Трудности: при первом применении Ingress его webhook ещё не был готов; после готовности контроллера манифест применён повторно. При повторной демонстрации в Compose часть запросов попала в период остановки сервиса; это отдельный неуспешный прогон, не включённый в результаты Kubernetes.")
para("Перспективы: общее состояние аналитического окна, надёжное хранилище, TLS и аутентификация, внешняя доставка уведомлений и испытания на реальных данных.")
para(keep("Команды воспроизведения"))
heading("5. Ссылки")
for url in (
    "https://go.dev/doc/",
    "https://redis.io/docs/latest/",
    "https://kubernetes.io/docs/",
    "https://prometheus.io/docs/",
    "https://grafana.com/docs/grafana/latest/",
    "https://github.com/koss4ok/MIFI_Makolov",
):
    link(url)
para("Полный код, YAML, скриншоты и логи: каталог проекта, README.md, k8s/, monitoring/, evidence/. Репозиторий указан как источник; актуальность опубликованной ветки зависит от последующей отправки локальных коммитов.")
heading("Приложение. Скриншоты")
para("Ниже — 11 снимков терминала Ubuntu с сохранёнными результатами. Полные логи находятся в evidence/.")

images = [
    ("quality.png", "Рисунок 1 — проверки статистики и тест гонок."),
    ("optimization.png", "Рисунок 2 — последовательные итерации оптимизации."),
    ("cluster.png", "Рисунок 3 — ресурсы Kubernetes."),
    ("smoke.png", "Рисунок 4 — API, Redis и метрики."),
    ("ingress.png", "Рисунок 5 — проверка Ingress."),
    ("grafana.png", "Рисунок 6 — дашборды через Grafana API."),
    ("alert.png", "Рисунок 7 — оповещение Alertmanager."),
    ("compose.png", "Рисунок 8 — контейнеры Docker Compose."),
    ("load.png", "Рисунок 9 — результаты нагрузочных тестов."),
    ("scaling.png", "Рисунок 10 — журнал масштабирования HPA."),
    ("profile.png", "Рисунок 11 — профиль pprof."),
]
for i, (filename, caption) in enumerate(images):
    if i % 2 == 0:
        doc.add_page_break()
    p = doc.add_paragraph()
    p.paragraph_format.space_after = Pt(0)
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.add_run().add_picture(str(root / "evidence" / "screenshots" / filename), width=Cm(15.5))
    c = doc.add_paragraph(caption, style="Caption")
    c.alignment = WD_ALIGN_PARAGRAPH.CENTER
    c.paragraph_format.space_after = Pt(2)

doc.save(out / "Отчёт.docx")
print("Подготовлен проект отчёта:", out / "Отчёт.docx")
