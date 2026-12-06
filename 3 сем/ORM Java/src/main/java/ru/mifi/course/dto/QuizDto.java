package ru.mifi.course.dto;

import java.util.List;

public record QuizDto(
        Long id,
        Long moduleId,
        String title,
        Integer timeLimit,
        int questionCount,
        List<QuestionDto> questions) {
}
