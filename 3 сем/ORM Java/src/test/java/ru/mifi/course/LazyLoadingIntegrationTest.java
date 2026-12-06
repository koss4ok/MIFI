package ru.mifi.course;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.LazyInitializationException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import ru.mifi.course.dto.CourseStructureDto;
import ru.mifi.course.entity.Category;
import ru.mifi.course.entity.Course;
import ru.mifi.course.entity.Lesson;
import ru.mifi.course.entity.Module;
import ru.mifi.course.entity.Role;
import ru.mifi.course.entity.User;
import ru.mifi.course.repository.CategoryRepository;
import ru.mifi.course.repository.CourseRepository;
import ru.mifi.course.repository.UserRepository;
import ru.mifi.course.service.CourseService;

/**
 * Демонстрирует «проблему ленивой загрузки» и способы её обхода.
 */
@SpringBootTest
@ActiveProfiles("test")
class LazyLoadingIntegrationTest {

    @Autowired
    private CourseRepository courseRepository;
    @Autowired
    private CategoryRepository categoryRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private CourseService courseService;

    @Test
    void lazyCollectionThrowsWhenSessionIsClosed() {
        Long courseId = prepareCourse();

        // Сессия репозитория уже закрыта, а коллекция modules не была загружена.
        Course course = courseRepository.findById(courseId).orElseThrow();
        assertThatThrownBy(() -> course.getModules().size())
                .isInstanceOf(LazyInitializationException.class);
    }

    @Test
    void joinFetchInitializesCollection() {
        Long courseId = prepareCourse();

        Course course = courseRepository.findWithModulesById(courseId).orElseThrow();
        assertThat(course.getModules()).hasSize(1);
    }

    @Test
    void serviceLoadsStructureInsideTransaction() {
        Long courseId = prepareCourse();

        CourseStructureDto structure = courseService.findStructure(courseId);
        assertThat(structure.modules()).hasSize(1);
        assertThat(structure.modules().get(0).lessons()).hasSize(1);
    }

    private Long prepareCourse() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Category category = categoryRepository.save(new Category("Категория " + suffix));
        User teacher = userRepository.save(new User("Преподаватель " + suffix,
                "teacher-" + suffix + "@test.ru", Role.TEACHER));
        Course course = new Course("Курс " + suffix, "Описание", "2 недели", LocalDate.now());
        course.setCategory(category);
        course.setTeacher(teacher);
        Module module = new Module(course, "Модуль 1", 1, null);
        module.getLessons().add(new Lesson(module, "Урок 1", "Текст", null));
        course.getModules().add(module);
        return courseRepository.save(course).getId();
    }
}
