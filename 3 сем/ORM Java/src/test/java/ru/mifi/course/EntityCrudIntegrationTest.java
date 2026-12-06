package ru.mifi.course;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import ru.mifi.course.entity.Category;
import ru.mifi.course.entity.Course;
import ru.mifi.course.entity.Enrollment;
import ru.mifi.course.entity.EnrollmentStatus;
import ru.mifi.course.entity.Lesson;
import ru.mifi.course.entity.Module;
import ru.mifi.course.entity.Profile;
import ru.mifi.course.entity.Role;
import ru.mifi.course.entity.User;
import ru.mifi.course.repository.CategoryRepository;
import ru.mifi.course.repository.CourseRepository;
import ru.mifi.course.repository.EnrollmentRepository;
import ru.mifi.course.repository.LessonRepository;
import ru.mifi.course.repository.ModuleRepository;
import ru.mifi.course.repository.ProfileRepository;
import ru.mifi.course.repository.UserRepository;

@SpringBootTest
@ActiveProfiles("test")
class EntityCrudIntegrationTest {

    @Autowired
    private UserRepository userRepository;
    @Autowired
    private ProfileRepository profileRepository;
    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private CourseRepository courseRepository;
    @Autowired
    private ModuleRepository moduleRepository;
    @Autowired
    private LessonRepository lessonRepository;
    @Autowired
    private EnrollmentRepository enrollmentRepository;

    @Test
    void userAndProfileAreSavedCascaded() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        User user = userRepository.save(new User("Студент " + suffix,
                "student-" + suffix + "@test.ru", Role.STUDENT));
        user.setProfile(new Profile(user, "Люблю Java", "https://example.com/avatar.png"));
        userRepository.save(user);

        Profile found = profileRepository.findByUserId(user.getId()).orElseThrow();
        assertThat(found.getUser().getId()).isEqualTo(user.getId());
        assertThat(found.getBio()).isEqualTo("Люблю Java");
        assertThat(found.getAvatarUrl()).isEqualTo("https://example.com/avatar.png");
    }

    @Test
    void courseModulesAndLessonsAreSavedCascaded() {
        Category category = categoryRepository.save(new Category("Категория " + suffix()));
        User teacher = userRepository.save(new User("Преподаватель " + suffix(),
                "teacher-" + suffix() + "@test.ru", Role.TEACHER));
        Course course = createCourse(category, teacher);
        courseRepository.save(course);

        assertThat(moduleRepository.findByCourseIdOrderByOrderIndexAsc(course.getId())).hasSize(1);
        Module module = course.getModules().get(0);
        assertThat(lessonRepository.findByModuleId(module.getId())).hasSize(1);
    }

    @Test
    void courseUpdateIsPersisted() {
        Category category = categoryRepository.save(new Category("Категория " + suffix()));
        User teacher = userRepository.save(new User("Преподаватель " + suffix(),
                "teacher-" + suffix() + "@test.ru", Role.TEACHER));
        Course course = courseRepository.save(createCourse(category, teacher));

        course.setTitle("Обновлённый курс");
        course.setDescription("Новое описание");
        courseRepository.save(course);

        Course found = courseRepository.findById(course.getId()).orElseThrow();
        assertThat(found.getTitle()).isEqualTo("Обновлённый курс");
        assertThat(found.getDescription()).isEqualTo("Новое описание");
    }

    @Test
    void deletingCourseRemovesModulesAndLessons() {
        Category category = categoryRepository.save(new Category("Категория " + suffix()));
        User teacher = userRepository.save(new User("Преподаватель " + suffix(),
                "teacher-" + suffix() + "@test.ru", Role.TEACHER));
        Course course = courseRepository.save(createCourse(category, teacher));
        Long moduleId = course.getModules().get(0).getId();
        Long lessonId = course.getModules().get(0).getLessons().get(0).getId();

        courseRepository.deleteById(course.getId());

        assertThat(moduleRepository.findById(moduleId)).isEmpty();
        assertThat(lessonRepository.findById(lessonId)).isEmpty();
    }

    @Test
    void enrollmentReferencesStudentAndCourse() {
        User student = userRepository.save(new User("Студент " + suffix(),
                "student-" + suffix() + "@test.ru", Role.STUDENT));
        Category category = categoryRepository.save(new Category("Категория " + suffix()));
        User teacher = userRepository.save(new User("Преподаватель " + suffix(),
                "teacher-" + suffix() + "@test.ru", Role.TEACHER));
        Course course = courseRepository.save(createCourse(category, teacher));

        Enrollment enrollment = enrollmentRepository.save(
                new Enrollment(student, course, LocalDate.now(), EnrollmentStatus.ACTIVE));

        Enrollment found = enrollmentRepository.findById(enrollment.getId()).orElseThrow();
        assertThat(found.getStudent().getId()).isEqualTo(student.getId());
        assertThat(found.getCourse().getId()).isEqualTo(course.getId());
        assertThat(found.getStatus()).isEqualTo(EnrollmentStatus.ACTIVE);
    }

    private Course createCourse(Category category, User teacher) {
        Course course = new Course("Курс " + suffix(), "Описание курса",
                "4 недели", LocalDate.now().plusDays(1));
        course.setCategory(category);
        course.setTeacher(teacher);
        Module module = new Module(course, "Модуль 1", 1, "Описание модуля");
        module.getLessons().add(new Lesson(module, "Урок 1", "Текст урока", null));
        course.getModules().add(module);
        return course;
    }

    private static String suffix() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
