package ru.mifi.course.dto;

import jakarta.validation.constraints.NotBlank;

public record SubmissionRequest(
        @NotBlank(message = "Решение не должно быть пустым") String content) {
}
