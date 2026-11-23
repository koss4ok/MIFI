package ru.mifi.course.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record GradeRequest(
        @NotNull(message = "Оценка обязательна")
        @Min(value = 0, message = "Оценка не может быть отрицательной")
        @Max(value = 100, message = "Оценка не может превышать 100") Integer score,
        String feedback) {
}
