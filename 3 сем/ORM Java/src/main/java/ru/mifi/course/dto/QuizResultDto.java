package ru.mifi.course.dto;

import java.time.LocalDateTime;

public record QuizResultDto(
        Long id,
        Long quizId,
        Long studentId,
        String studentName,
        Integer score,
        boolean passed,
        LocalDateTime takenAt) {
}
