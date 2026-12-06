package ru.mifi.course.dto;

import java.time.LocalDateTime;

public record NotificationDto(
        Long id,
        String message,
        boolean read,
        LocalDateTime createdAt) {
}
