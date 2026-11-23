package ru.mifi.course.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mifi.course.entity.AnswerOption;

public interface AnswerOptionRepository extends JpaRepository<AnswerOption, Long> {

    List<AnswerOption> findByQuestionId(Long questionId);
}
