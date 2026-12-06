package ru.mifi.course.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.course.dto.CourseDto;
import ru.mifi.course.dto.CourseRequest;
import ru.mifi.course.dto.CourseStructureDto;
import ru.mifi.course.dto.LessonDto;
import ru.mifi.course.dto.ModuleDto;
import ru.mifi.course.dto.ModuleRequest;
import ru.mifi.course.dto.LessonRequest;
import ru.mifi.course.entity.Category;
import ru.mifi.course.entity.Course;
import ru.mifi.course.entity.Lesson;
import ru.mifi.course.entity.Module;
import ru.mifi.course.entity.Role;
import ru.mifi.course.entity.Tag;
import ru.mifi.course.entity.User;
import ru.mifi.course.exception.ResourceNotFoundException;
import ru.mifi.course.repository.CategoryRepository;
import ru.mifi.course.repository.CourseRepository;
import ru.mifi.course.repository.EnrollmentRepository;
import ru.mifi.course.repository.LessonRepository;
import ru.mifi.course.repository.ModuleRepository;
import ru.mifi.course.repository.TagRepository;
import ru.mifi.course.repository.UserRepository;

@Service
@Transactional(readOnly = true)
public class CourseService {

    private final CourseRepository courseRepository;
    private final ModuleRepository moduleRepository;
    private final LessonRepository lessonRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final TagRepository tagRepository;
    private final EnrollmentRepository enrollmentRepository;

    public CourseService(CourseRepository courseRepository,
                         ModuleRepository moduleRepository,
                         LessonRepository lessonRepository,
                         CategoryRepository categoryRepository,
                         UserRepository userRepository,
                         TagRepository tagRepository,
                         EnrollmentRepository enrollmentRepository) {
        this.courseRepository = courseRepository;
        this.moduleRepository = moduleRepository;
        this.lessonRepository = lessonRepository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.tagRepository = tagRepository;
        this.enrollmentRepository = enrollmentRepository;
    }

    public List<CourseDto> findAll() {
        return courseRepository.findAllByOrderByTitleAsc().stream()
                .map(this::toDto)
                .toList();
    }

    public CourseDto findById(Long id) {
        return toDto(requireCourse(id));
    }

    /**
     * Возвращает курс вместе со структурой «модули -> уроки».
     * Ленивые коллекции догружаются здесь, внутри транзакции, отдельными запросами,
     * чтобы избежать проблемы LazyInitializationException на уровне REST API.
     */
    public CourseStructureDto findStructure(Long id) {
        Course course = courseRepository.findDetailedById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Курс с id " + id + " не найден"));
        List<ModuleDto> modules = moduleRepository.findByCourseIdOrderByOrderIndexAsc(id).stream()
                .map(module -> new ModuleDto(
                        module.getId(),
                        module.getCourse().getId(),
                        module.getTitle(),
                        module.getOrderIndex(),
                        module.getDescription(),
                        lessonRepository.findByModuleId(module.getId()).stream()
                                .map(lesson -> new LessonDto(lesson.getId(), lesson.getModule().getId(),
                                        lesson.getTitle(), lesson.getContent(), lesson.getVideoUrl()))
                                .toList()))
                .toList();
        return new CourseStructureDto(toDto(course), modules);
    }

    @Transactional
    public CourseDto create(CourseRequest request) {
        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Категория с id " + request.categoryId() + " не найдена"));
        User teacher = userRepository.findById(request.teacherId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Преподаватель с id " + request.teacherId() + " не найден"));
        if (teacher.getRole() == Role.STUDENT) {
            throw new IllegalArgumentException("Пользователь со ролью STUDENT не может вести курс");
        }
        Course course = new Course(request.title(), request.description(),
                request.duration(), request.startDate());
        course.setCategory(category);
        course.setTeacher(teacher);
        applyTags(course, request.tagIds());
        return toDto(courseRepository.save(course));
    }

    @Transactional
    public CourseDto update(Long id, CourseRequest request) {
        Course course = requireCourse(id);
        Category category = categoryRepository.findById(request.categoryId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Категория с id " + request.categoryId() + " не найдена"));
        User teacher = userRepository.findById(request.teacherId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Преподаватель с id " + request.teacherId() + " не найден"));
        if (teacher.getRole() == Role.STUDENT) {
            throw new IllegalArgumentException("Пользователь со ролью STUDENT не может вести курс");
        }
        course.setTitle(request.title());
        course.setDescription(request.description());
        course.setDuration(request.duration());
        course.setStartDate(request.startDate());
        course.setCategory(category);
        course.setTeacher(teacher);
        applyTags(course, request.tagIds());
        return toDto(course);
    }

    @Transactional
    public void delete(Long id) {
        Course course = requireCourse(id);
        if (enrollmentRepository.countByCourseId(id) > 0) {
            throw new IllegalStateException("Нельзя удалить курс, на который уже записаны студенты");
        }
        courseRepository.delete(course);
    }

    @Transactional
    public ModuleDto addModule(Long courseId, ModuleRequest request) {
        Course course = requireCourse(courseId);
        int order = request.orderIndex() != null ? request.orderIndex() : course.getModules().size() + 1;
        Module saved = moduleRepository.save(
                new Module(course, request.title(), order, request.description()));
        return new ModuleDto(saved.getId(), courseId, saved.getTitle(),
                saved.getOrderIndex(), saved.getDescription(), List.of());
    }

    @Transactional
    public LessonDto addLesson(Long moduleId, LessonRequest request) {
        Module module = moduleRepository.findById(moduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Модуль с id " + moduleId + " не найден"));
        Lesson saved = lessonRepository.save(new Lesson(module, request.title(),
                request.content(), request.videoUrl()));
        return new LessonDto(saved.getId(), moduleId, saved.getTitle(),
                saved.getContent(), saved.getVideoUrl());
    }

    public ModuleDto getModule(Long moduleId) {
        Module module = moduleRepository.findById(moduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Модуль с id " + moduleId + " не найден"));
        return new ModuleDto(module.getId(), module.getCourse().getId(), module.getTitle(),
                module.getOrderIndex(), module.getDescription(),
                lessonRepository.findByModuleId(moduleId).stream()
                        .map(CourseService::toLessonDto)
                        .toList());
    }

    public LessonDto getLesson(Long lessonId) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new ResourceNotFoundException("Урок с id " + lessonId + " не найден"));
        return toLessonDto(lesson);
    }

    @Transactional
    public ModuleDto updateModule(Long moduleId, ModuleRequest request) {
        Module module = moduleRepository.findById(moduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Модуль с id " + moduleId + " не найден"));
        module.setTitle(request.title());
        if (request.orderIndex() != null) {
            module.setOrderIndex(request.orderIndex());
        }
        module.setDescription(request.description());
        return getModule(moduleId);
    }

    @Transactional
    public void deleteModule(Long moduleId) {
        Module module = moduleRepository.findById(moduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Модуль с id " + moduleId + " не найден"));
        moduleRepository.delete(module);
    }

    @Transactional
    public LessonDto updateLesson(Long lessonId, LessonRequest request) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new ResourceNotFoundException("Урок с id " + lessonId + " не найден"));
        lesson.setTitle(request.title());
        lesson.setContent(request.content());
        lesson.setVideoUrl(request.videoUrl());
        return toLessonDto(lesson);
    }

    @Transactional
    public void deleteLesson(Long lessonId) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new ResourceNotFoundException("Урок с id " + lessonId + " не найден"));
        lessonRepository.delete(lesson);
    }

    private static LessonDto toLessonDto(Lesson lesson) {
        return new LessonDto(lesson.getId(), lesson.getModule().getId(),
                lesson.getTitle(), lesson.getContent(), lesson.getVideoUrl());
    }

    public Course requireCourse(Long id) {
        return courseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Курс с id " + id + " не найден"));
    }

    private void applyTags(Course course, List<Long> tagIds) {
        course.getTags().clear();
        if (tagIds == null || tagIds.isEmpty()) {
            return;
        }
        for (Long tagId : tagIds) {
            Tag tag = tagRepository.findById(tagId)
                    .orElseThrow(() -> new ResourceNotFoundException("Тег с id " + tagId + " не найден"));
            course.getTags().add(tag);
        }
    }

    private CourseDto toDto(Course course) {
        String categoryName = course.getCategory() != null ? course.getCategory().getName() : null;
        String teacherName = course.getTeacher() != null ? course.getTeacher().getName() : null;
        List<String> tags = course.getTags().stream().map(Tag::getName).sorted().toList();
        return new CourseDto(course.getId(), course.getTitle(), course.getDescription(),
                course.getDuration(), course.getStartDate(), categoryName, teacherName,
                course.getModules().size(), tags);
    }
}
