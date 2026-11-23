package ru.mifi.course.dto;

import java.util.List;

public record ModuleDto(
        Long id,
        Long courseId,
        String title,
        Integer orderIndex,
        String description,
        List<LessonDto> lessons) {
}
