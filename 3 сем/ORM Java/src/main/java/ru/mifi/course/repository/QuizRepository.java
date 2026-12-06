package ru.mifi.course.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.mifi.course.entity.Quiz;

public interface QuizRepository extends JpaRepository<Quiz, Long> {

    List<Quiz> findByModuleId(Long moduleId);

    @Query("select q from Quiz q left join fetch q.questions qq left join fetch qq.options where q.id = :id")
    Optional<Quiz> findWithQuestionsById(@Param("id") Long id);
}
