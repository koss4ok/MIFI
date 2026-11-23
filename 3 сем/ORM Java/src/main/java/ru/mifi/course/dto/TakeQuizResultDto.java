package ru.mifi.course.dto;

public record TakeQuizResultDto(
        Long submissionId,
        Integer score,
        Integer totalQuestions,
        boolean passed) {
}
