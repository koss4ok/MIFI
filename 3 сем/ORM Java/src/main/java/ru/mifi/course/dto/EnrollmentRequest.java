package ru.mifi.course.dto;

import jakarta.validation.constraints.NotNull;

public record EnrollmentRequest(
        @NotNull(message = "Идентификатор студента обязателен") Long studentId) {
}
