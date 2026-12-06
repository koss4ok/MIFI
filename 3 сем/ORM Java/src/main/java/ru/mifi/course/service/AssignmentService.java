package ru.mifi.course.service;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.course.dto.AssignmentDto;
import ru.mifi.course.dto.AssignmentRequest;
import ru.mifi.course.dto.SubmissionDto;
import ru.mifi.course.entity.Assignment;
import ru.mifi.course.entity.Lesson;
import ru.mifi.course.entity.Role;
import ru.mifi.course.entity.Submission;
import ru.mifi.course.entity.SubmissionStatus;
import ru.mifi.course.entity.User;
import ru.mifi.course.exception.DuplicateResourceException;
import ru.mifi.course.exception.ResourceNotFoundException;
import ru.mifi.course.repository.AssignmentRepository;
import ru.mifi.course.repository.LessonRepository;
import ru.mifi.course.repository.SubmissionRepository;
import ru.mifi.course.repository.UserRepository;

@Service
@Transactional(readOnly = true)
public class AssignmentService {

    private final AssignmentRepository assignmentRepository;
    private final SubmissionRepository submissionRepository;
    private final LessonRepository lessonRepository;
    private final UserRepository userRepository;

    public AssignmentService(AssignmentRepository assignmentRepository,
                             SubmissionRepository submissionRepository,
                             LessonRepository lessonRepository,
                             UserRepository userRepository) {
        this.assignmentRepository = assignmentRepository;
        this.submissionRepository = submissionRepository;
        this.lessonRepository = lessonRepository;
        this.userRepository = userRepository;
    }

    public List<AssignmentDto> listByLesson(Long lessonId) {
        return assignmentRepository.findByLessonId(lessonId).stream()
                .map(AssignmentService::toDto)
                .toList();
    }

    public List<AssignmentDto> listByCourse(Long courseId) {
        return assignmentRepository.findByCourseId(courseId).stream()
                .map(AssignmentService::toDto)
                .toList();
    }

    public AssignmentDto findById(Long id) {
        return toDto(requireAssignment(id));
    }

    public SubmissionDto findSubmission(Long id) {
        return toDto(requireSubmission(id));
    }

    public List<SubmissionDto> listByAssignment(Long assignmentId) {
        return submissionRepository.findByAssignmentId(assignmentId).stream()
                .map(AssignmentService::toDto)
                .toList();
    }

    public List<SubmissionDto> listByStudent(Long studentId) {
        return submissionRepository.findByStudentId(studentId).stream()
                .map(AssignmentService::toDto)
                .toList();
    }

    @Transactional
    public AssignmentDto create(Long lessonId, AssignmentRequest request) {
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new ResourceNotFoundException("Урок с id " + lessonId + " не найден"));
        Assignment saved = assignmentRepository.save(new Assignment(lesson, request.title(),
                request.description(), request.dueDate(), request.maxScore()));
        return toDto(saved);
    }

    @Transactional
    public void delete(Long id) {
        Assignment assignment = requireAssignment(id);
        assignmentRepository.delete(assignment);
    }

    @Transactional
    public AssignmentDto update(Long id, AssignmentRequest request) {
        Assignment assignment = requireAssignment(id);
        assignment.setTitle(request.title());
        assignment.setDescription(request.description());
        assignment.setDueDate(request.dueDate());
        assignment.setMaxScore(request.maxScore());
        return toDto(assignment);
    }

    /**
     * Студент отправляет решение. Один студент может отправить только одно решение
     * на каждое задание: повторная отправка отклоняется на уровне сервиса и ограничения БД.
     */
    @Transactional
    public SubmissionDto submit(Long assignmentId, Long studentId, String content) {
        Assignment assignment = requireAssignment(assignmentId);
        User student = userRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Пользователь с id " + studentId + " не найден"));
        if (student.getRole() != Role.STUDENT) {
            throw new IllegalArgumentException("Решения могут отправлять только пользователи со ролью STUDENT");
        }
        if (submissionRepository.existsByAssignmentIdAndStudentId(assignmentId, studentId)) {
            throw new DuplicateResourceException("Решение по этому заданию уже отправлено");
        }
        Submission saved = submissionRepository.save(new Submission(assignment, student,
                LocalDateTime.now(), content, SubmissionStatus.SUBMITTED));
        return toDto(saved);
    }

    @Transactional
    public SubmissionDto grade(Long submissionId, Integer score, String feedback) {
        Submission submission = requireSubmission(submissionId);
        int maxScore = submission.getAssignment().getMaxScore();
        if (score < 0 || score > maxScore) {
            throw new IllegalArgumentException(
                    "Оценка должна быть в диапазоне от 0 до " + maxScore);
        }
        submission.setScore(score);
        submission.setFeedback(feedback);
        submission.setStatus(SubmissionStatus.GRADED);
        return toDto(submission);
    }

    public Assignment requireAssignment(Long id) {
        return assignmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Задание с id " + id + " не найдено"));
    }

    private Submission requireSubmission(Long id) {
        return submissionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Решение с id " + id + " не найдено"));
    }

    private static AssignmentDto toDto(Assignment assignment) {
        return new AssignmentDto(assignment.getId(), assignment.getLesson().getId(),
                assignment.getTitle(), assignment.getDescription(),
                assignment.getDueDate(), assignment.getMaxScore());
    }

    private static SubmissionDto toDto(Submission submission) {
        return new SubmissionDto(submission.getId(),
                submission.getAssignment().getId(),
                submission.getStudent().getId(),
                submission.getStudent().getName(),
                submission.getSubmittedAt(),
                submission.getContent(),
                submission.getScore(),
                submission.getFeedback(),
                submission.getStatus());
    }
}
