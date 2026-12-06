package ru.mifi.course.service;

import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.course.dto.EnrollmentDto;
import ru.mifi.course.entity.Course;
import ru.mifi.course.entity.Enrollment;
import ru.mifi.course.entity.EnrollmentStatus;
import ru.mifi.course.entity.Role;
import ru.mifi.course.entity.User;
import ru.mifi.course.exception.DuplicateResourceException;
import ru.mifi.course.exception.ResourceNotFoundException;
import ru.mifi.course.repository.CourseRepository;
import ru.mifi.course.repository.EnrollmentRepository;
import ru.mifi.course.repository.UserRepository;

@Service
@Transactional(readOnly = true)
public class EnrollmentService {

    private final EnrollmentRepository enrollmentRepository;
    private final UserRepository userRepository;
    private final CourseRepository courseRepository;

    public EnrollmentService(EnrollmentRepository enrollmentRepository,
                             UserRepository userRepository,
                             CourseRepository courseRepository) {
        this.enrollmentRepository = enrollmentRepository;
        this.userRepository = userRepository;
        this.courseRepository = courseRepository;
    }

    public List<EnrollmentDto> listByCourse(Long courseId) {
        return enrollmentRepository.findByCourseId(courseId).stream()
                .map(EnrollmentService::toDto)
                .toList();
    }

    public List<EnrollmentDto> listByStudent(Long studentId) {
        return enrollmentRepository.findByStudentId(studentId).stream()
                .map(EnrollmentService::toDto)
                .toList();
    }

    @Transactional
    public EnrollmentDto enroll(Long courseId, Long studentId) {
        User student = userRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Пользователь с id " + studentId + " не найден"));
        if (student.getRole() != Role.STUDENT) {
            throw new IllegalArgumentException("На курс могут записаться только пользователи со ролью STUDENT");
        }
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Курс с id " + courseId + " не найден"));
        if (enrollmentRepository.existsByStudentIdAndCourseId(studentId, courseId)) {
            throw new DuplicateResourceException("Студент уже записан на этот курс");
        }
        Enrollment saved = enrollmentRepository.save(
                new Enrollment(student, course, LocalDate.now(), EnrollmentStatus.ACTIVE));
        return toDto(saved);
    }

    @Transactional
    public void unenroll(Long courseId, Long studentId) {
        enrollmentRepository.deleteByStudentIdAndCourseId(studentId, courseId);
    }

    @Transactional
    public void unenrollById(Long enrollmentId) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Запись на курс с id " + enrollmentId + " не найдена"));
        enrollmentRepository.delete(enrollment);
    }

    @Transactional
    public EnrollmentDto complete(Long enrollmentId) {
        Enrollment enrollment = enrollmentRepository.findById(enrollmentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Запись на курс с id " + enrollmentId + " не найдена"));
        enrollment.setStatus(EnrollmentStatus.COMPLETED);
        return toDto(enrollment);
    }

    private static EnrollmentDto toDto(Enrollment enrollment) {
        return new EnrollmentDto(enrollment.getId(),
                enrollment.getStudent().getId(),
                enrollment.getStudent().getName(),
                enrollment.getCourse().getId(),
                enrollment.getCourse().getTitle(),
                enrollment.getEnrollDate(),
                enrollment.getStatus());
    }
}
