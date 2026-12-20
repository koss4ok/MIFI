#!/usr/bin/env python3
"""Build an editable PowerPoint presentation from the measured project results."""
from pathlib import Path
from pptx import Presentation
from pptx.dml.color import RGBColor
from pptx.enum.shapes import MSO_SHAPE, MSO_CONNECTOR
from pptx.enum.text import PP_ALIGN, MSO_ANCHOR
from pptx.oxml.xmlchemy import OxmlElement
from pptx.util import Inches, Pt

root = Path(__file__).resolve().parent.parent
out = Path.home() / ".local" / "share" / "stream-deliverables"
out.mkdir(parents=True, exist_ok=True)
slides = Presentation()
slides.slide_width, slides.slide_height = Inches(13.333), Inches(7.5)
blank = slides.slide_layouts[6]
black = RGBColor(0, 0, 0)
white = RGBColor(255, 255, 255)
gray = RGBColor(238, 238, 238)

def text(slide, x, y, w, h, value, size=20, bold=False, align=PP_ALIGN.LEFT):
    box = slide.shapes.add_textbox(Inches(x), Inches(y), Inches(w), Inches(h))
    tf = box.text_frame
    tf.clear()
    tf.word_wrap = True
    tf.margin_left = tf.margin_right = Inches(.04)
    tf.margin_top = tf.margin_bottom = Inches(.03)
    for i, line in enumerate(value.split("\n")):
        p = tf.paragraphs[0] if i == 0 else tf.add_paragraph()
        p.text = line
        p.alignment = align
        p.font.name = "Times New Roman"
        p.font.size = Pt(size)
        p.font.bold = bold
        p.font.color.rgb = black
        p.space_after = Pt(6)
    return box

def frame(title, subtitle=""):
    s = slides.slides.add_slide(blank)
    s.background.fill.solid()
    s.background.fill.fore_color.rgb = white
    text(s, .48, .23, 12.3, .52, title, 29, True)
    line = s.shapes.add_shape(MSO_SHAPE.RECTANGLE, Inches(.5), Inches(.94), Inches(12.25), Inches(.025))
    line.fill.solid(); line.fill.fore_color.rgb = black; line.line.fill.background()
    if subtitle:
        text(s, .5, 1.03, 12.2, .35, subtitle, 13)
    text(s, 12.3, 7.1, .5, .25, str(len(slides.slides)), 11, align=PP_ALIGN.RIGHT)
    return s

def rect(slide, x, y, w, h, label, size=18):
    r = slide.shapes.add_shape(MSO_SHAPE.ROUNDED_RECTANGLE, Inches(x), Inches(y), Inches(w), Inches(h))
    r.fill.solid(); r.fill.fore_color.rgb = gray
    r.line.color.rgb = black
    tf = r.text_frame
    tf.clear(); tf.vertical_anchor = MSO_ANCHOR.MIDDLE
    tf.word_wrap = True
    p = tf.paragraphs[0]; p.text = label; p.alignment = PP_ALIGN.CENTER
    p.font.name = "Times New Roman"; p.font.size = Pt(size); p.font.color.rgb = black
    return r

def line(slide, x1, y1, x2, y2, arrow=True):
    a = slide.shapes.add_connector(MSO_CONNECTOR.STRAIGHT, Inches(x1), Inches(y1), Inches(x2), Inches(y2))
    a.line.color.rgb = black
    a.line.width = Pt(1.5)
    if arrow:
        tail = OxmlElement("a:tailEnd")
        tail.set("type", "triangle")
        a._element.spPr.get_or_add_ln().append(tail)

def image(slide, file, x, y, w, h, crop_bottom=0):
    pic = slide.shapes.add_picture(str(root / file), Inches(x), Inches(y), width=Inches(w), height=Inches(h))
    pic.crop_bottom = crop_bottom
    return pic

s = frame("Потоковый high-load сервис", "Статистическая оптимизация нагрузки без обученной ИИ-модели")
text(s, .7, 1.65, 11.8, 1.1, "Go · Redis · Kubernetes · Prometheus · Grafana", 31, True)
text(s, .72, 3.0, 11.5, 1.9, "Цель: обработка HTTP-событий и выявление аномалий\nСреда: локальный Ubuntu / WSL 2 + kind\nЛокальный кластер выбран для воспроизводимости и отсутствия затрат на облако.", 22)
text(s, .72, 5.55, 11.7, .65, "Minikube, Killercoda и облако в эксперименте не использовались.", 17)

s = frame("Архитектура решения", "Поток данных, маршрутизация, аналитика и наблюдаемость")
rect(s, .55, 2.25, 1.7, .8, "HTTP-клиент")
rect(s, 2.7, 2.25, 1.6, .8, "Ingress")
rect(s, 4.75, 1.7, 2.45, 1.85, "Kubernetes Service\nGo Pods\nканал → аналитика")
rect(s, 7.65, 2.25, 1.7, .8, "Redis\nTTL 5 мин")
rect(s, 4.9, 4.35, 2.15, .8, "HPA 2–5\nCPU 70%")
rect(s, 9.8, 2.25, 2.75, .8, "Prometheus → Grafana")
line(s, 2.25, 2.65, 2.7, 2.65); line(s, 4.3, 2.65, 4.75, 2.65)
line(s, 7.2, 2.65, 7.65, 2.65)
line(s, 11.0, 3.05, 11.0, 3.8, False)
line(s, 11.0, 3.8, 7.3, 3.8, False)
line(s, 7.3, 3.8, 7.0, 3.55)
line(s, 5.95, 4.35, 5.95, 3.55)
text(s, .65, 5.7, 12, .7, "POST /analyze → прогноз и z-score → JSON + асинхронная запись в кэш.", 20)

s = frame("Статистическая аналитика на Go")
text(s, .65, 1.35, 7.25, 4.1,
     "r.Prediction = w.mean\nstd := math.Sqrt(math.Max(0, w.m2) /\n    float64(w.count))\nif w.count >= 10 && std > 1e-9 {\n    r.ZScore = (value - r.Prediction) / std\n    r.Anomaly = math.Abs(r.ZScore) > 2\n}", 19)
text(s, 8.1, 1.4, 4.65, 4.9,
     "• Окно: 50 предыдущих событий\n• Прогноз: rolling average CPU\n• z-score: порог |z| > 2\n• Первая версия: 70,61 нс/op\n• Итерация 2: 12,04 нс/op\n• Синтетика: 941/941 в допуске ±10%", 18)
text(s, .7, 6.45, 11.8, .38, "Микробенчмарк окна не равен производительности полного HTTP-сервиса.", 15)

s = frame("Развёртывание в Kubernetes", "Использован kind, а не Minikube или Killercoda")
text(s, .6, 1.5, 6.0, 4.6,
     "kind create cluster --name stream-lab\nbash k8s/addons.sh\ndocker build -t stream-service:local .\nkind load docker-image \\\n  stream-service:local --name stream-lab\nbash k8s/deploy.sh\nkubectl get pods,svc,hpa,ingress", 17)
text(s, 7.0, 1.5, 5.65, 4.5,
     "kind: Deployment\nspec:\n  replicas: 2\n  template:\n    spec:\n      containers:\n      - name: service\n        image: stream-service:local\n        resources:\n          requests: {cpu: 100m}", 17)
text(s, .7, 6.45, 11.7, .4, "Redis, Ingress nginx, metrics-server и HPA описаны манифестами; Helm не использовался.", 15)

s = frame("Проверка развёртывания")
image(s, "evidence/screenshots/cluster.png", .55, 1.25, 8.8, 5.45, .14)
text(s, 9.65, 1.58, 3.05, 4.8, "• Две реплики Go\n• Redis и мониторинг работают\n• Ingress и HPA созданы\n• Локальный kind", 19)

s = frame("Мониторинг: нагрузка и задержки", "Реальный снимок Grafana во время Kubernetes-эксперимента")
image(s, "evidence/grafana-load.png", .5, 1.34, 8.4, 4.85, .34)
text(s, 9.1, 1.52, 3.6, 4.8, "scrape_interval: 5s\n\nsum(rate(stream_samples_total[1m]))\n\np95: histogram_quantile по корзинам", 16)
text(s, .58, 6.5, 11.7, .4, "Grafana p95 — приближение; клиентский p95 измерен генератором.", 15)

s = frame("Мониторинг: аномалии", "Реальный снимок Grafana; порог оповещения — более 5 аномалий за минуту")
image(s, "evidence/grafana-analytics.png", .5, 1.32, 8.5, 4.9, .34)
text(s, 9.2, 1.55, 3.4, 4.65, "increase(stream_anomalies_total[1m])\n\nСреднее CPU по репликам\n\nОшибки и пропуски Redis", 17)

s = frame("Масштабирование: два источника", "График целей Prometheus и фактический журнал HPA — разные показатели")
image(s, "evidence/grafana-scaling-compose.png", .52, 1.46, 6.05, 3.55, .34)
image(s, "evidence/screenshots/scaling.png", 6.85, 1.46, 5.95, 3.55, .35)
text(s, .58, 5.2, 5.95, 1.2, "Grafana / Compose: одна доступная цель. Это не значение desiredReplicas HPA.", 16)
text(s, 6.9, 5.2, 5.8, 1.2, "Kubernetes: HPA после повышенной нагрузки — 2 → 4, затем 4/4 Ready.", 16)

s = frame("Нагрузочные испытания", "Открытый Go-генератор; kubectl port-forward на одну реплику")
image(s, "evidence/screenshots/load.png", .55, 1.34, 8.05, 4.85, .33)
text(s, 8.9, 1.55, 3.85, 4.55,
     "500 RPS · 5 минут\n150 000 OK, ошибок 0\np95 = 1,643 мс\n\n1000 RPS · 1 минута\n60 000 OK, ошибок 0\np95 = 1,754 мс", 18)
text(s, .6, 6.5, 12, .38, "Задержка включает port-forward; ожидание в очереди генератора не учитывается.", 15)

s = frame("Заключение")
text(s, .7, 1.4, 11.95, 4.65,
     "• Работают потоковая аналитика, Redis, Kubernetes и мониторинг.\n"
     "• Оптимизация выполнена итеративно и проверена относительно исходной формулы.\n"
     "• Трудности: ожидание Ingress webhook и повторный запуск окружения WSL.\n"
     "• Перспективы: общее окно реплик, надёжное хранилище, TLS и реальные данные.\n"
     "• Результаты синтетические и зависят от конкретной локальной среды.", 21)
text(s, .72, 6.48, 11.9, .35, "Код, манифесты и полные логи: README.md, k8s/, monitoring/, evidence/.", 15)

slides.save(out / "Презентация.pptx")
print("Создана презентация:", out / "Презентация.pptx", "слайдов:", len(slides.slides))
