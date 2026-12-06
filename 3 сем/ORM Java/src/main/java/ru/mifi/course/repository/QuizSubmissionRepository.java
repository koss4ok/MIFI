package ru.mifi.course.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.mifi.course.entity.QuizSubmission;

public interface QuizSubmissionRepository extends JpaRepository<QuizSubmission, Long> {

    List<QuizSubmission> findByStudentId(Long studentId);

    long countByStudentId(Long studentId);

    List<QuizSubmission> findByQuizId(Long quizId);

    boolean existsByQuizIdAndStudentId(Long quizId, Long studentId);

    @Query("select s from QuizSubmission s where s.quiz.module.course.id = :courseId order by s.takenAt desc")
    List<QuizSubmission> findByCourseId(@Param("courseId") Long courseId);
}
