package ru.mifi.course.dto;

import jakarta.validation.constraints.NotBlank;

public record LessonRequest(
        @NotBlank(message = "Название урока не должно быть пустым") String title,
        String content,
        String videoUrl) {
}
