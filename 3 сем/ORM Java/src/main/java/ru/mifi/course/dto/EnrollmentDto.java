package ru.mifi.course.dto;

import java.time.LocalDate;
import ru.mifi.course.entity.EnrollmentStatus;

public record EnrollmentDto(
        Long id,
        Long studentId,
        String studentName,
        Long courseId,
        String courseTitle,
        LocalDate enrollDate,
        EnrollmentStatus status) {
}
