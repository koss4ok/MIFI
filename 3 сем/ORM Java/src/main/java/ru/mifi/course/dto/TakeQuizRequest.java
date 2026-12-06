package ru.mifi.course.dto;

import jakarta.validation.constraints.NotNull;
import java.util.Map;

public record TakeQuizRequest(
        @NotNull(message = "Ответы обязательны") Map<Long, Long> answers) {
}
