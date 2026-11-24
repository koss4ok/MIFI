package ru.mifi.course.web;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.mifi.course.dto.EnrollmentDto;
import ru.mifi.course.dto.EnrollmentRequest;
import ru.mifi.course.service.CourseService;
import ru.mifi.course.service.EnrollmentService;
import ru.mifi.course.service.UserService;

@RestController
public class EnrollmentController {

    private final EnrollmentService enrollmentService;
    private final CourseService courseService;
    private final UserService userService;

    public EnrollmentController(EnrollmentService enrollmentService,
                                CourseService courseService,
                                UserService userService) {
        this.enrollmentService = enrollmentService;
        this.courseService = courseService;
        this.userService = userService;
    }

    @GetMapping("/api/courses/{courseId}/students")
    public List<EnrollmentDto> listStudents(@PathVariable Long courseId) {
        courseService.requireCourse(courseId);
        return enrollmentService.listByCourse(courseId);
    }

    @GetMapping("/api/enrollments/student/{studentId}")
    public List<EnrollmentDto> listCourses(@PathVariable Long studentId) {
        userService.requireById(studentId);
        return enrollmentService.listByStudent(studentId);
    }

    @PostMapping("/api/courses/{courseId}/enroll")
    public ResponseEntity<EnrollmentDto> enroll(@PathVariable Long courseId,
                                                @Valid @RequestBody EnrollmentRequest request) {
        EnrollmentDto created = enrollmentService.enroll(courseId, request.studentId());
        return ResponseEntity.created(URI.create("/api/enrollments/" + created.id())).body(created);
    }

    @DeleteMapping("/api/courses/{courseId}/enroll")
    public ResponseEntity<Void> unenroll(@PathVariable Long courseId,
                                         @RequestParam Long studentId) {
        enrollmentService.unenroll(courseId, studentId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/api/enrollments/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        enrollmentService.unenrollById(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/enrollments/{id}/complete")
    public EnrollmentDto complete(@PathVariable Long id) {
        return enrollmentService.complete(id);
    }
}
