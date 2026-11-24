package ru.mifi.course;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import ru.mifi.course.dto.AssignmentRequest;
import ru.mifi.course.dto.CourseRequest;
import ru.mifi.course.dto.CourseStructureDto;
import ru.mifi.course.dto.EnrollmentDto;
import ru.mifi.course.dto.LessonRequest;
import ru.mifi.course.dto.ModuleDto;
import ru.mifi.course.dto.ModuleRequest;
import ru.mifi.course.dto.QuestionRequest;
import ru.mifi.course.dto.QuizRequest;
import ru.mifi.course.dto.ReviewDto;
import ru.mifi.course.dto.SubmissionDto;
import ru.mifi.course.dto.TakeQuizResultDto;
import ru.mifi.course.dto.UserRequest;
import ru.mifi.course.entity.EnrollmentStatus;
import ru.mifi.course.entity.QuestionType;
import ru.mifi.course.entity.Role;
import ru.mifi.course.entity.SubmissionStatus;
import ru.mifi.course.exception.DuplicateResourceException;
import ru.mifi.course.service.AssignmentService;
import ru.mifi.course.service.CategoryService;
import ru.mifi.course.service.CourseService;
import ru.mifi.course.service.EnrollmentService;
import ru.mifi.course.service.QuizService;
import ru.mifi.course.service.ReviewService;
import ru.mifi.course.service.UserService;

@SpringBootTest
@ActiveProfiles("test")
class ServiceIntegrationTest {

    @Autowired
    private UserService userService;
    @Autowired
    private CategoryService categoryService;
    @Autowired
    private CourseService courseService;
    @Autowired
    private EnrollmentService enrollmentService;
    @Autowired
    private AssignmentService assignmentService;
    @Autowired
    private QuizService quizService;
    @Autowired
    private ReviewService reviewService;

    @Test
    void enrollmentIsUniqueAndCanBeCancelled() {
        Long studentId = createStudent();
        Long courseId = createCourse();

        EnrollmentDto enrollment = enrollmentService.enroll(courseId, studentId);
        assertThat(enrollment.status()).isEqualTo(EnrollmentStatus.ACTIVE);

        assertThatThrownBy(() -> enrollmentService.enroll(courseId, studentId))
                .isInstanceOf(DuplicateResourceException.class);
        assertThat(enrollmentService.listByCourse(courseId)).hasSize(1);

        enrollmentService.unenroll(courseId, studentId);
        assertThat(enrollmentService.listByCourse(courseId)).isEmpty();
    }

    @Test
    void studentCanSubmitOnceAndTeacherCanGrade() {
        Long studentId = createStudent();
        Long moduleId = createModule(createCourse());
        Long lessonId = courseService.addLesson(moduleId,
                new LessonRequest("Урок", "Текст", null)).id();
        var assignment = assignmentService.create(lessonId, new AssignmentRequest(
                "Задание", "Условие", LocalDate.now().plusDays(2), 100));

        SubmissionDto submission = assignmentService.submit(assignment.id(), studentId, "Моё решение");
        assertThat(submission.status()).isEqualTo(SubmissionStatus.SUBMITTED);
        assertThat(submission.score()).isNull();

        assertThatThrownBy(() -> assignmentService.submit(assignment.id(), studentId, "Повтор"))
                .isInstanceOf(DuplicateResourceException.class);

        SubmissionDto graded = assignmentService.grade(submission.id(), 85, "Хорошая работа");
        assertThat(graded.score()).isEqualTo(85);
        assertThat(graded.status()).isEqualTo(SubmissionStatus.GRADED);
        assertThat(assignmentService.listByAssignment(assignment.id())).hasSize(1);
    }

    @Test
    void quizIsScoredAndResultIsStored() {
        Long studentId = createStudent();
        Long moduleId = createModule(createCourse());
        Long quizId = quizService.create(moduleId, new QuizRequest("Тест", 10)).id();
        quizService.addQuestion(quizId, new QuestionRequest("Верный ответ?",
                QuestionType.SINGLE_CHOICE,
                List.of(new QuestionRequest.OptionRequest("Да", true),
                        new QuestionRequest.OptionRequest("Нет", false))));

        var view = quizService.findById(quizId);
        Long questionId = view.questions().get(0).id();
        Long correctOptionId = view.questions().get(0).options().stream()
                .filter(option -> option.text().equals("Да"))
                .findFirst().orElseThrow().id();

        TakeQuizResultDto result = quizService.takeQuiz(quizId, studentId, Map.of(questionId, correctOptionId));
        assertThat(result.score()).isEqualTo(100);
        assertThat(result.totalQuestions()).isEqualTo(1);
        assertThat(result.passed()).isTrue();
        assertThat(quizService.listByStudent(studentId)).hasSize(1);
    }

    @Test
    void wrongAnswersLeadToFailingScore() {
        Long studentId = createStudent();
        Long moduleId = createModule(createCourse());
        Long quizId = quizService.create(moduleId, new QuizRequest("Сложный тест", 5)).id();
        quizService.addQuestion(quizId, new QuestionRequest("Верный ответ?",
                QuestionType.SINGLE_CHOICE,
                List.of(new QuestionRequest.OptionRequest("Да", true),
                        new QuestionRequest.OptionRequest("Нет", false))));

        var view = quizService.findById(quizId);
        Long questionId = view.questions().get(0).id();
        Long wrongOptionId = view.questions().get(0).options().stream()
                .filter(option -> option.text().equals("Нет"))
                .findFirst().orElseThrow().id();

        TakeQuizResultDto result = quizService.takeQuiz(quizId, studentId, Map.of(questionId, wrongOptionId));
        assertThat(result.score()).isZero();
        assertThat(result.passed()).isFalse();
    }

    @Test
    void courseStructureIsLoadedWithoutLazyProblems() {
        Long courseId = createCourse();
        Long moduleId = courseService.addModule(courseId, new ModuleRequest("Модуль 1", 1, null)).id();
        courseService.addLesson(moduleId, new LessonRequest("Урок 1", "Текст", null));

        CourseStructureDto structure = courseService.findStructure(courseId);
        assertThat(structure.modules()).hasSize(1);
        assertThat(structure.modules().get(0).lessons()).hasSize(1);
        assertThat(structure.course().title()).startsWith("Курс");
    }

    @Test
    void reviewIsStoredForCourse() {
        Long studentId = createStudent();
        Long courseId = createCourse();

        ReviewDto review = reviewService.create(courseId, studentId, 5, "Отлично");
        assertThat(review.rating()).isEqualTo(5);
        assertThat(reviewService.listByCourse(courseId)).hasSize(1);
    }

    @Test
    void onlyTeacherCanLeadCourse() {
        Long studentId = createStudent();
        Long categoryId = createCategory();

        assertThatThrownBy(() -> courseService.create(new CourseRequest(
                "Негодный курс", "Описание", categoryId, studentId, "1 неделя",
                LocalDate.now(), List.of())))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void enrolledCourseCannotBeDeleted() {
        Long studentId = createStudent();
        Long courseId = createCourse();
        enrollmentService.enroll(courseId, studentId);

        assertThatThrownBy(() -> courseService.delete(courseId))
                .isInstanceOf(IllegalStateException.class);
    }

    private Long createCourse() {
        Long categoryId = createCategory();
        Long teacherId = createTeacher();
        String suffix = suffix();
        return courseService.create(new CourseRequest("Курс " + suffix, "Описание курса",
                categoryId, teacherId, "2 недели", LocalDate.now().plusDays(1), List.of())).id();
    }

    private Long createModule(Long courseId) {
        ModuleDto module = courseService.addModule(courseId, new ModuleRequest("Модуль", 1, null));
        return module.id();
    }

    private Long createTeacher() {
        String suffix = suffix();
        return userService.create(new UserRequest("Преподаватель " + suffix,
                "teacher-" + suffix + "@test.ru", Role.TEACHER, null, null)).id();
    }

    private Long createStudent() {
        String suffix = suffix();
        return userService.create(new UserRequest("Студент " + suffix,
                "student-" + suffix + "@test.ru", Role.STUDENT, null, null)).id();
    }

    private Long createCategory() {
        return categoryService.create("Категория " + suffix()).id();
    }

    private static String suffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
