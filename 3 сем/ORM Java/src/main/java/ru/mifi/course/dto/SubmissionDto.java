package ru.mifi.course.dto;

import java.time.LocalDateTime;
import ru.mifi.course.entity.SubmissionStatus;

public record SubmissionDto(
        Long id,
        Long assignmentId,
        Long studentId,
        String studentName,
        LocalDateTime submittedAt,
        String content,
        Integer score,
        String feedback,
        SubmissionStatus status) {
}
