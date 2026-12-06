package ru.mifi.course.dto;

import java.time.LocalDateTime;

public record ReviewDto(
        Long id,
        Long courseId,
        Long studentId,
        String studentName,
        Integer rating,
        String comment,
        LocalDateTime createdAt) {
}
