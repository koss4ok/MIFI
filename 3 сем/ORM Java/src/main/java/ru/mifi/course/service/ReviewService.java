package ru.mifi.course.service;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.course.dto.ReviewDto;
import ru.mifi.course.entity.Course;
import ru.mifi.course.entity.CourseReview;
import ru.mifi.course.entity.User;
import ru.mifi.course.exception.ResourceNotFoundException;
import ru.mifi.course.repository.CourseRepository;
import ru.mifi.course.repository.CourseReviewRepository;
import ru.mifi.course.repository.UserRepository;

@Service
@Transactional(readOnly = true)
public class ReviewService {

    private final CourseReviewRepository reviewRepository;
    private final CourseRepository courseRepository;
    private final UserRepository userRepository;

    public ReviewService(CourseReviewRepository reviewRepository,
                         CourseRepository courseRepository,
                         UserRepository userRepository) {
        this.reviewRepository = reviewRepository;
        this.courseRepository = courseRepository;
        this.userRepository = userRepository;
    }

    public List<ReviewDto> listByCourse(Long courseId) {
        return reviewRepository.findByCourseId(courseId).stream()
                .map(ReviewService::toDto)
                .toList();
    }

    public List<ReviewDto> listByStudent(Long studentId) {
        return reviewRepository.findByStudentId(studentId).stream()
                .map(ReviewService::toDto)
                .toList();
    }

    @Transactional
    public ReviewDto create(Long courseId, Long studentId, Integer rating, String comment) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Курс с id " + courseId + " не найден"));
        User student = userRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Пользователь с id " + studentId + " не найден"));
        CourseReview saved = reviewRepository.save(new CourseReview(course, student,
                rating, comment, LocalDateTime.now()));
        return toDto(saved);
    }

    private static ReviewDto toDto(CourseReview review) {
        return new ReviewDto(review.getId(),
                review.getCourse().getId(),
                review.getStudent().getId(),
                review.getStudent().getName(),
                review.getRating(),
                review.getComment(),
                review.getCreatedAt());
    }
}
