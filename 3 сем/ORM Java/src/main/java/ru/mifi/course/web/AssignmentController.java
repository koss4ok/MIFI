package ru.mifi.course.web;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.mifi.course.dto.AssignmentDto;
import ru.mifi.course.dto.AssignmentRequest;
import ru.mifi.course.dto.GradeRequest;
import ru.mifi.course.dto.SubmissionDto;
import ru.mifi.course.dto.SubmissionRequest;
import ru.mifi.course.service.AssignmentService;

@RestController
@RequestMapping("/api")
public class AssignmentController {

    private final AssignmentService assignmentService;

    public AssignmentController(AssignmentService assignmentService) {
        this.assignmentService = assignmentService;
    }

    @GetMapping("/assignments/{id}")
    public AssignmentDto findById(@PathVariable Long id) {
        return assignmentService.findById(id);
    }

    @GetMapping("/lessons/{lessonId}/assignments")
    public List<AssignmentDto> listByLesson(@PathVariable Long lessonId) {
        return assignmentService.listByLesson(lessonId);
    }

    @GetMapping("/courses/{courseId}/assignments")
    public List<AssignmentDto> listByCourse(@PathVariable Long courseId) {
        return assignmentService.listByCourse(courseId);
    }

    @PostMapping("/lessons/{lessonId}/assignments")
    public ResponseEntity<AssignmentDto> create(@PathVariable Long lessonId,
                                                @Valid @RequestBody AssignmentRequest request) {
        AssignmentDto created = assignmentService.create(lessonId, request);
        return ResponseEntity.created(URI.create("/api/assignments/" + created.id())).body(created);
    }

    @PutMapping("/assignments/{id}")
    public AssignmentDto update(@PathVariable Long id,
                                @Valid @RequestBody AssignmentRequest request) {
        return assignmentService.update(id, request);
    }

    @DeleteMapping("/assignments/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        assignmentService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/assignments/{assignmentId}/submit")
    public ResponseEntity<SubmissionDto> submit(@PathVariable Long assignmentId,
                                               @RequestParam Long studentId,
                                               @Valid @RequestBody SubmissionRequest request) {
        SubmissionDto created = assignmentService.submit(assignmentId, studentId, request.content());
        return ResponseEntity.created(URI.create("/api/submissions/" + created.id())).body(created);
    }

    @GetMapping("/assignments/{assignmentId}/submissions")
    public List<SubmissionDto> listSubmissions(@PathVariable Long assignmentId) {
        return assignmentService.listByAssignment(assignmentId);
    }

    @GetMapping("/submissions/{id}")
    public SubmissionDto getSubmission(@PathVariable Long id) {
        return assignmentService.findSubmission(id);
    }

    @PutMapping("/submissions/{submissionId}/grade")
    public SubmissionDto grade(@PathVariable Long submissionId,
                               @Valid @RequestBody GradeRequest request) {
        return assignmentService.grade(submissionId, request.score(), request.feedback());
    }
}
