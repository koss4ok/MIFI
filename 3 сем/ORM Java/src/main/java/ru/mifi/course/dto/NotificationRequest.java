package ru.mifi.course.dto;

import jakarta.validation.constraints.NotBlank;

public record NotificationRequest(
        @NotBlank(message = "Текст уведомления не должен быть пустым") String message) {
}
