package ru.mifi.course.dto;

public record LessonDto(
        Long id,
        Long moduleId,
        String title,
        String content,
        String videoUrl) {
}
