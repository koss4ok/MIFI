package ru.mifi.course.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record QuizRequest(
        @NotBlank(message = "Название теста не должно быть пустым") String title,
        Integer timeLimit) {
}
