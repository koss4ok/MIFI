package ru.mifi.course.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Универсальный запрос для сущностей, у которых есть только название
 * (категории и теги).
 */
public record NameRequest(
        @NotBlank(message = "Название не должно быть пустым") String name) {
}
