package ru.mifi.course.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;

public record CourseRequest(
        @NotBlank(message = "Название курса не должно быть пустым") String title,
        String description,
        @NotNull(message = "Категория обязательна") Long categoryId,
        @NotNull(message = "Преподаватель обязателен") Long teacherId,
        String duration,
        LocalDate startDate,
        List<Long> tagIds) {
}
