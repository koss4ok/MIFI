package ru.mifi.course.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.mifi.course.entity.Assignment;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {

    List<Assignment> findByLessonId(Long lessonId);

    @Query("select a from Assignment a where a.lesson.module.course.id = :courseId order by a.dueDate")
    List<Assignment> findByCourseId(@Param("courseId") Long courseId);
}
