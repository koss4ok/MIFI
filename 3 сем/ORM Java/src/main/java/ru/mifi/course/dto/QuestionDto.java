package ru.mifi.course.dto;

import java.util.List;
import ru.mifi.course.entity.QuestionType;

public record QuestionDto(
        Long id,
        String text,
        QuestionType type,
        List<OptionDto> options) {
}
