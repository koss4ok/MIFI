package ru.mifi.course.dto;

import jakarta.validation.constraints.NotBlank;

public record ModuleRequest(
        @NotBlank(message = "Название модуля не должно быть пустым") String title,
        Integer orderIndex,
        String description) {
}
