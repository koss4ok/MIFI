package ru.mifi.course.dto;

import java.time.LocalDate;
import java.util.List;

public record CourseDto(
        Long id,
        String title,
        String description,
        String duration,
        LocalDate startDate,
        String categoryName,
        String teacherName,
        int moduleCount,
        List<String> tags) {
}
