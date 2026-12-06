package ru.mifi.course.config;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import ru.mifi.course.dto.AssignmentRequest;
import ru.mifi.course.dto.CourseRequest;
import ru.mifi.course.dto.LessonRequest;
import ru.mifi.course.dto.ModuleRequest;
import ru.mifi.course.dto.QuestionRequest;
import ru.mifi.course.dto.QuizRequest;
import ru.mifi.course.dto.UserRequest;
import ru.mifi.course.entity.AnswerOption;
import ru.mifi.course.entity.QuestionType;
import ru.mifi.course.entity.Role;
import ru.mifi.course.repository.AnswerOptionRepository;
import ru.mifi.course.repository.QuestionRepository;
import ru.mifi.course.repository.UserRepository;
import ru.mifi.course.service.AssignmentService;
import ru.mifi.course.service.CategoryService;
import ru.mifi.course.service.CourseService;
import ru.mifi.course.service.EnrollmentService;
import ru.mifi.course.service.NotificationService;
import ru.mifi.course.service.QuizService;
import ru.mifi.course.service.ReviewService;
import ru.mifi.course.service.TagService;
import ru.mifi.course.service.UserService;

/**
 * Наполняет базу демонстрационными данными при первом запуске.
 * В тестах отключён профилем {@code test}, чтобы не мешать проверкам CRUD.
 */
@Configuration
@Profile("!test")
@ConditionalOnProperty(name = "app.demo.enabled", havingValue = "true", matchIfMissing = true)
public class DemoData {

    private static final Logger log = LoggerFactory.getLogger(DemoData.class);

    private final UserService userService;
    private final CategoryService categoryService;
    private final CourseService courseService;
    private final EnrollmentService enrollmentService;
    private final AssignmentService assignmentService;
    private final QuizService quizService;
    private final ReviewService reviewService;
    private final NotificationService notificationService;
    private final TagService tagService;
    private final UserRepository userRepository;
    private final QuestionRepository questionRepository;
    private final AnswerOptionRepository answerOptionRepository;

    public DemoData(UserService userService,
                    CategoryService categoryService,
                    CourseService courseService,
                    EnrollmentService enrollmentService,
                    AssignmentService assignmentService,
                    QuizService quizService,
                    ReviewService reviewService,
                    NotificationService notificationService,
                    TagService tagService,
                    UserRepository userRepository,
                    QuestionRepository questionRepository,
                    AnswerOptionRepository answerOptionRepository) {
        this.userService = userService;
        this.categoryService = categoryService;
        this.courseService = courseService;
        this.enrollmentService = enrollmentService;
        this.assignmentService = assignmentService;
        this.quizService = quizService;
        this.reviewService = reviewService;
        this.notificationService = notificationService;
        this.tagService = tagService;
        this.userRepository = userRepository;
        this.questionRepository = questionRepository;
        this.answerOptionRepository = answerOptionRepository;
    }

    @Bean
    CommandLineRunner seedDemoData() {
        return args -> {
            if (userRepository.count() > 0) {
                log.info("Демонстрационные данные уже есть, пропускаем наполнение");
                return;
            }
            log.info("Наполняем базу демонстрационными данными");

            Long adminId = userService.create(new UserRequest("Администратор", "admin@mifi.ru",
                    Role.ADMIN, "Администратор учебной платформы", null)).id();
            Long teacherId = userService.create(new UserRequest("Иван Петров", "teacher@mifi.ru",
                    Role.TEACHER, "Преподаватель ORM и Hibernate", null)).id();
            Long annaId = userService.create(new UserRequest("Анна Смирнова", "anna@mifi.ru",
                    Role.STUDENT, "Студентка 3 курса", null)).id();
            Long petrId = userService.create(new UserRequest("Пётр Иванов", "petr@mifi.ru",
                    Role.STUDENT, "Студент 3 курса", null)).id();

            Long programmingId = categoryService.create("Программирование").id();
            categoryService.create("Базы данных");

            Long javaTag = tagService.getOrCreate("Java").getId();
            Long hibernateTag = tagService.getOrCreate("Hibernate").getId();
            tagService.getOrCreate("SQL");

            Long courseId = courseService.create(new CourseRequest(
                    "Основы Hibernate",
                    "Курс по работе с JPA и Hibernate: сущности, связи, ленивая загрузка и транзакции.",
                    programmingId,
                    teacherId,
                    "6 недель",
                    LocalDate.now().minusDays(7),
                    List.of(javaTag, hibernateTag))).id();

            Long module1Id = courseService.addModule(courseId, new ModuleRequest(
                    "Введение в ORM", 1, "Знакомство с проблемой объектно-реляционного несоответствия.")).id();
            Long module2Id = courseService.addModule(courseId, new ModuleRequest(
                    "Сущности и связи", 2, "JPA-аннотации, типы связей и ленивая загрузка.")).id();

            Long lesson1Id = courseService.addLesson(module1Id, new LessonRequest(
                    "Что такое ORM", "ORM сопоставляет объекты Java таблицам реляционной базы.",
                    "https://example.com/video/orm")).id();
            Long lesson2Id = courseService.addLesson(module2Id, new LessonRequest(
                    "Аннотации JPA", "@Entity, @Table, @Id, @GeneratedValue и другие аннотации.",
                    null)).id();
            Long lesson3Id = courseService.addLesson(module2Id, new LessonRequest(
                    "Ленивая загрузка",
                    "Почему коллекции по умолчанию LAZY и когда возникает LazyInitializationException.",
                    null)).id();

            Long assignment1Id = assignmentService.create(lesson1Id, new AssignmentRequest(
                    "Установка и настройка проекта",
                    "Создайте Maven-проект с зависимостями Spring Boot и Hibernate.",
                    LocalDate.now().plusDays(7), 100)).id();
            Long assignment2Id = assignmentService.create(lesson2Id, new AssignmentRequest(
                    "Описание сущности User",
                    "Опишите сущность User с полями id, name, email и ролью.",
                    LocalDate.now().plusDays(10), 100)).id();
            assignmentService.create(lesson3Id, new AssignmentRequest(
                    "Исследование LazyInitializationException",
                    "Воспроизведите ошибку и опишите способ её устранения.",
                    LocalDate.now().plusDays(14), 50));

            Long quizId = quizService.create(module2Id, new QuizRequest("Тест по модулю 2", 15)).id();
            quizService.addQuestion(quizId, new QuestionRequest(
                    "Какой аннотацией отмечается класс сущности?",
                    QuestionType.SINGLE_CHOICE,
                    List.of(new QuestionRequest.OptionRequest("@Entity", true),
                            new QuestionRequest.OptionRequest("@Table", false),
                            new QuestionRequest.OptionRequest("@Component", false),
                            new QuestionRequest.OptionRequest("@Repository", false))));
            quizService.addQuestion(quizId, new QuestionRequest(
                    "Какой тип загрузки по умолчанию у @ManyToOne?",
                    QuestionType.SINGLE_CHOICE,
                    List.of(new QuestionRequest.OptionRequest("LAZY", false),
                            new QuestionRequest.OptionRequest("EAGER", true),
                            new QuestionRequest.OptionRequest("NONE", false))));
            quizService.addQuestion(quizId, new QuestionRequest(
                    "Что возникнет при обращении к ленивой коллекции вне сессии?",
                    QuestionType.SINGLE_CHOICE,
                    List.of(new QuestionRequest.OptionRequest("LazyInitializationException", true),
                            new QuestionRequest.OptionRequest("NullPointerException", false),
                            new QuestionRequest.OptionRequest("EntityNotFoundException", false))));

            enrollmentService.enroll(courseId, annaId);
            enrollmentService.enroll(courseId, petrId);

            Long annaSubmission = assignmentService.submit(assignment1Id, annaId,
                    "Проект создан, Hibernate подключён, контекст запускается.").id();
            assignmentService.grade(annaSubmission, 90, "Хорошо, проект собирается.");
            assignmentService.submit(assignment2Id, petrId,
                    "Сущность User описана, добавил валидацию полей.");

            Map<Long, Long> correctAnswers = correctAnswers(quizId);
            quizService.takeQuiz(quizId, annaId, correctAnswers);

            reviewService.create(courseId, annaId, 5, "Отличный курс, всё понятно!");

            notificationService.create(annaId, "Вы записаны на курс «Основы Hibernate»");
            notificationService.create(petrId, "Вы записаны на курс «Основы Hibernate»");
            notificationService.create(teacherId, "Новый студент записался на курс «Основы Hibernate»");

            log.info("Демонстрационные данные готовы: пользователи {}, курс {}, тест {}",
                    adminId, courseId, quizId);
        };
    }

    /**
     * Собирает ответы, помеченные как правильные, чтобы студент в демо-данных
     * прошёл тест на 100 %.
     */
    private Map<Long, Long> correctAnswers(Long quizId) {
        Map<Long, Long> answers = new HashMap<>();
        questionRepository.findByQuizId(quizId).forEach(question -> {
            answerOptionRepository.findByQuestionId(question.getId()).stream()
                    .filter(AnswerOption::isCorrect)
                    .findFirst()
                    .ifPresent(option -> answers.put(question.getId(), option.getId()));
        });
        return answers;
    }
}
