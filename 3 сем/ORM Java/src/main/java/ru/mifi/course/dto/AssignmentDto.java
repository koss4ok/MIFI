package ru.mifi.course.dto;

import java.time.LocalDate;

public record AssignmentDto(
        Long id,
        Long lessonId,
        String title,
        String description,
        LocalDate dueDate,
        Integer maxScore) {
}
