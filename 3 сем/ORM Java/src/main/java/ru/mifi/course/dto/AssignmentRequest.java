package ru.mifi.course.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record AssignmentRequest(
        @NotBlank(message = "Название задания не должно быть пустым") String title,
        String description,
        LocalDate dueDate,
        @NotNull(message = "Максимальный балл обязателен")
        @Min(value = 1, message = "Максимальный балл должен быть положительным") Integer maxScore) {
}
