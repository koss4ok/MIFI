# Учебная платформа онлайн-курсов (ORM / Hibernate)

Учебный проект по дисциплине «ORM (Java)». Серверное приложение на Spring Boot,
Spring Data JPA и Hibernate с базой данных PostgreSQL.

Платформа позволяет:

- вести каталог категорий, тегов и курсов;
- добавлять в курс модули и уроки;
- регистрировать пользователей с ролями `STUDENT`, `TEACHER`, `ADMIN`;
- записывать студентов на курсы и отслеживать статус записи;
- выдавать задания к урокам, принимать решения и оценивать их;
- проводить тесты с вопросами и вариантами ответов, сохранять результаты;
- собирать отзывы о курсах.

## Технологии

- Java 17, Spring Boot 3.5;
- Spring Data JPA / Hibernate 6;
- PostgreSQL (для интеграционных тестов — H2 в памяти);
- Maven (в репозитории есть `mvnw`/`mvnw.cmd`);
- OpenAPI / Swagger UI (`springdoc-openapi`).

## Требования

- JDK 17 или новее;
- PostgreSQL 14+ (для работы приложения);
- Docker + Docker Compose — опционально, для быстрого запуска PostgreSQL и приложения.

## Запуск без Docker

1. Установите PostgreSQL и создайте базу:

   ```sql
   CREATE DATABASE orm_platform;
   ```

2. При необходимости задайте параметры подключения через переменные окружения
   (значения по умолчанию указаны в `src/main/resources/application.yml`):

   | Переменная | Назначение | По умолчанию |
   |---|---|---|
   | `DB_URL` | JDBC-URL PostgreSQL | `jdbc:postgresql://localhost:5432/orm_platform` |
   | `DB_USERNAME` | Пользователь БД | `postgres` |
   | `DB_PASSWORD` | Пароль БД | `postgres` |
   | `DB_DDL_AUTO` | Режим создания схемы Hibernate | `update` |
   | `SERVER_PORT` | Порт приложения | `8080` |
   | `DEMO_DATA` | Наполнять базу демо-данными (`true`/`false`) | `true` |

3. Соберите и запустите приложение:

   ```powershell
   .\mvnw.cmd spring-boot:run
   ```

   Или соберите jar и запустите его:

   ```powershell
   .\mvnw.cmd -DskipTests package
   java -jar target\orm-course-platform-1.0.0-SNAPSHOT.jar
   ```

4. Откройте Swagger UI: <http://localhost:8080/swagger-ui.html>.

Схема базы создаётся и обновляется автоматически по моделям (`ddl-auto=update`).
При первом старте с `DEMO_DATA=true` база наполняется демонстрационными данными.

## Запуск через Docker Compose

Из папки проекта:

```bash
docker compose up --build
```

Поднимутся два контейнера:

- `db` — PostgreSQL 16 с базой `orm_platform`;
- `app` — приложение на порту 8080.

Параметры можно переопределить в `docker-compose.yml` или через файл `.env`.

Под управлением профиля `dev` схема обновляется через `ddl-auto=update`,
профиль `test` переключает приложение на H2 в памяти для тестов. Профиль
включается параметром `--spring.profiles.active=dev`.

## Демонстрационные данные

При первом запуске создаются пользователи:

| Email | Роль |
|---|---|
| `admin@mifi.ru` | ADMIN |
| `teacher@mifi.ru` | TEACHER |
| `anna@mifi.ru` | STUDENT |
| `petr@mifi.ru` | STUDENT |

а также категории «Программирование» и «Базы данных», теги `Java`, `Hibernate`,
`SQL`, курс «Основы Hibernate» с двумя модулями, уроками, заданиями, тестом,
записями студентов, оценками и отзывом. Наполнение выполняется один раз; при
повторном запуске существующие данные не дублируются. В тестах демо-данные
отключены профилем `test`.

## Модель данных

В проекте 16 сущностей и все три типа связей JPA:

| Сущность | Ключевые связи |
|---|---|
| `User` | 1-1 с `Profile`; 1-M с `Course` (преподаватель), `Enrollment`, `Submission`, `QuizSubmission`, `CourseReview`, `Notification` |
| `Profile` | 1-1 с `User` |
| `Category` | 1-M с `Course` |
| `Course` | M-1 с `Category` и `User`; 1-M с `Module`, `Enrollment`, `CourseReview`; M-M с `Tag` через `course_tag` |
| `Tag` | M-M с `Course` |
| `Enrollment` | M-1 с `User` и `Course` |
| `Module` | M-1 с `Course`; 1-M с `Lesson`, `Quiz` |
| `Lesson` | M-1 с `Module`; 1-M с `Assignment` |
| `Assignment` | M-1 с `Lesson`; 1-M с `Submission` |
| `Submission` | M-1 с `Assignment` и `User` |
| `Quiz` | M-1 с `Module`; 1-M с `Question`, `QuizSubmission` |
| `Question` | M-1 с `Quiz`; 1-M с `AnswerOption` |
| `AnswerOption` | M-1 с `Question` |
| `QuizSubmission` | M-1 с `Quiz` и `User` |
| `CourseReview` | M-1 с `Course` и `User` |
| `Notification` | M-1 с `User` |

Коллекции связанных объектов настроены как `LAZY`; внешние ключи и уникальные
ограничения описаны аннотациями (`@JoinColumn`, `@UniqueConstraint`,
`@JoinTable`). Каскадные операции включены там, где дочерние сущности принадлежат
агрегату: например, удаление курса удаляет его модули, уроки, задания и решения.

## Ленивая загрузка

`spring.jpa.open-in-view` отключён, поэтому обращение к ленивой коллекции после
закрытия сессии приводит к `LazyInitializationException`. Это продемонстрировано
в `LazyLoadingIntegrationTest`:

- `lazyCollectionThrowsWhenSessionIsClosed` — ожидает исключение;
- `joinFetchInitializesCollection` — коллекция загружается через `JOIN FETCH`
  (`CourseRepository.findWithModulesById`);
- `serviceLoadsStructureInsideTransaction` — структура курса собирается в
  транзакции сервиса отдельными запросами (`CourseService.findStructure`).

## REST API

Все ответы — JSON. Ошибки возвращаются в формате `ProblemDetail`:
`404` — ресурс не найден, `409` — нарушение уникальности, `400` — ошибка валидации,
`500` — внутренняя ошибка.

### Пользователи и категории

| Метод и путь | Назначение |
|---|---|
| GET `/api/users` | Список пользователей |
| GET `/api/users/{id}` | Пользователь |
| POST `/api/users` | Создать: `name`, `email`, `role`, `bio`, `avatarUrl` |
| PUT `/api/users/{id}` | Обновить пользователя |
| DELETE `/api/users/{id}` | Удалить (запрещено при связанных данных) |
| GET `/api/users/{id}/profile` | Профиль |
| GET `/api/users/{id}/enrollments` | Записи студента на курсы |
| GET `/api/users/{id}/submissions` | Решения студента |
| GET `/api/users/{id}/quiz-results` | Результаты тестов студента |
| GET `/api/users/{userId}/notifications` | Уведомления |
| POST `/api/users/{userId}/notifications` | Создать уведомление |
| PUT `/api/notifications/{id}/read` | Отметить прочитанным |
| GET, POST `/api/categories`; PUT, DELETE `/api/categories/{id}` | Категории (`name`) |
| GET, POST `/api/tags` | Теги (`name`) |

### Курсы, модули и уроки

| Метод и путь | Назначение |
|---|---|
| GET `/api/courses` | Список курсов |
| GET `/api/courses/{id}` | Карточка курса |
| GET `/api/courses/{id}/structure` | Структура: модули и уроки |
| POST `/api/courses` | Создать: `title`, `description`, `categoryId`, `teacherId`, `duration`, `startDate`, `tagIds` |
| PUT `/api/courses/{id}` | Обновить курс |
| DELETE `/api/courses/{id}` | Удалить курс (запрещено, если есть записи) |
| POST `/api/courses/{id}/modules` | Добавить модуль: `title`, `orderIndex`, `description` |
| GET `/api/modules/{moduleId}` | Модуль с уроками |
| PUT `/api/modules/{moduleId}` | Обновить модуль |
| DELETE `/api/modules/{moduleId}` | Удалить модуль (каскадно с уроками) |
| POST `/api/modules/{moduleId}/lessons` | Добавить урок: `title`, `content`, `videoUrl` |
| GET `/api/lessons/{lessonId}` | Урок |
| PUT `/api/lessons/{lessonId}` | Обновить урок |
| DELETE `/api/lessons/{lessonId}` | Удалить урок |

### Запись на курс

| Метод и путь | Назначение |
|---|---|
| POST `/api/courses/{courseId}/enroll` | Записать студента: `{"studentId": 1}` |
| DELETE `/api/courses/{courseId}/enroll?studentId=1` | Отписать |
| DELETE `/api/enrollments/{id}` | Удалить запись |
| POST `/api/enrollments/{id}/complete` | Завершить курс |
| GET `/api/courses/{courseId}/students` | Студенты курса |
| GET `/api/enrollments/student/{studentId}` | Курсы студента |

### Задания и решения

| Метод и путь | Назначение |
|---|---|
| GET `/api/assignments/{id}` | Задание |
| GET `/api/lessons/{lessonId}/assignments` | Задания урока |
| GET `/api/courses/{courseId}/assignments` | Задания курса |
| POST `/api/lessons/{lessonId}/assignments` | Создать: `title`, `description`, `dueDate`, `maxScore` |
| PUT `/api/assignments/{id}` | Обновить задание |
| DELETE `/api/assignments/{id}` | Удалить задание |
| POST `/api/assignments/{assignmentId}/submit?studentId=1` | Отправить решение: `{"content": "..."}` |
| GET `/api/assignments/{assignmentId}/submissions` | Решения по заданию |
| GET `/api/submissions/{id}` | Решение |
| PUT `/api/submissions/{submissionId}/grade` | Оценить: `score`, `feedback` |

### Тесты и отзывы

| Метод и путь | Назначение |
|---|---|
| GET `/api/modules/{moduleId}/quizzes` | Тесты модуля |
| POST `/api/modules/{moduleId}/quizzes` | Создать тест: `title`, `timeLimit` |
| GET `/api/quizzes/{id}` | Тест с вопросами и вариантами |
| DELETE `/api/quizzes/{id}` | Удалить тест |
| POST `/api/quizzes/{id}/questions` | Добавить вопрос: `text`, `type`, `options` |
| POST `/api/quizzes/{id}/take?studentId=1` | Пройти тест: `{"answers": {"<questionId>": <optionId>}}` |
| GET `/api/quizzes/{id}/results` | Результаты теста |
| GET `/api/courses/{courseId}/quiz-results` | Результаты по курсу |
| POST `/api/courses/{courseId}/reviews?studentId=1` | Отзыв: `rating`, `comment` |
| GET `/api/courses/{courseId}/reviews` | Отзывы курса |

В текущей реализации на каждый вопрос выбирается один вариант ответа — этого
достаточно для проверки знаний и сохранения результата; тип вопроса
`MULTIPLE_CHOICE` сохраняется как задел под будущее расширение.

## Пример запроса (PowerShell)

```powershell
$course = Invoke-RestMethod http://localhost:8080/api/courses/1
$course.title
Invoke-RestMethod http://localhost:8080/api/courses/1/structure
Invoke-RestMethod "http://localhost:8080/api/assignments/1/submissions"
```

## Структура проекта

```
src/main/java/ru/mifi/course/
├── CoursePlatformApplication.java
├── config/        — конфигурация и наполнение демо-данными
├── dto/           — записи запросов и ответов API
├── entity/        — JPA-сущности и перечисления
├── exception/     — исключения предметной области
├── repository/    — репозитории Spring Data JPA
├── service/       — бизнес-логика и подсчёт результатов теста
└── web/           — REST-контроллеры и глобальная обработка ошибок
src/test/java/      — юнит- и интеграционные тесты
src/test/resources/application-test.yml
```

## Тестирование

```powershell
.\mvnw.cmd test
```

Тесты используют H2 в режиме PostgreSQL (профиль `test`), поэтому внешняя база
не нужна. Покрытие:

- `QuizScoringTest` — юнит-тесты подсчёта процента и зачёта теста;
- `EntityCrudIntegrationTest` — каскадное сохранение, чтение, обновление и
  удаление пользователей, курсов, модулей, уроков и записей;
- `ServiceIntegrationTest` — уникальность записи на курс, однократная отправка
  решения, оценка, подсчёт теста, структура курса, отзывы;
- `LazyLoadingIntegrationTest` — `LazyInitializationException` вне сессии и её
  обход через `JOIN FETCH` и сервисный метод;
- `RestApiIntegrationTest` — CRUD через REST, валидация (400), отсутствующий
  ресурс (404), дублирование записи (409) и полный учебный сценарий.

## Автоматизация

- `Dockerfile` — сборка jar и запуск на JRE 17;
- `docker-compose.yml` — PostgreSQL 16 + приложение;
- `.github/workflows/ci.yml` — запуск тестов при push и pull request.
