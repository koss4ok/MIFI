package ru.mifi.course.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mifi.course.entity.CourseReview;

public interface CourseReviewRepository extends JpaRepository<CourseReview, Long> {

    List<CourseReview> findByCourseId(Long courseId);

    List<CourseReview> findByStudentId(Long studentId);

    long countByStudentId(Long studentId);
}
