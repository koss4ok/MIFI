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
import org.springframework.web.bind.annotation.RestController;
import ru.mifi.course.dto.EnrollmentDto;
import ru.mifi.course.dto.ProfileDto;
import ru.mifi.course.dto.SubmissionDto;
import ru.mifi.course.dto.UserDto;
import ru.mifi.course.dto.UserRequest;
import ru.mifi.course.dto.QuizResultDto;
import ru.mifi.course.service.AssignmentService;
import ru.mifi.course.service.EnrollmentService;
import ru.mifi.course.service.QuizService;
import ru.mifi.course.service.UserService;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;
    private final EnrollmentService enrollmentService;
    private final AssignmentService assignmentService;
    private final QuizService quizService;

    public UserController(UserService userService,
                          EnrollmentService enrollmentService,
                          AssignmentService assignmentService,
                          QuizService quizService) {
        this.userService = userService;
        this.enrollmentService = enrollmentService;
        this.assignmentService = assignmentService;
        this.quizService = quizService;
    }

    @GetMapping
    public List<UserDto> findAll() {
        return userService.findAll();
    }

    @GetMapping("/{id}")
    public UserDto findById(@PathVariable Long id) {
        return userService.findById(id);
    }

    @PostMapping
    public ResponseEntity<UserDto> create(@Valid @RequestBody UserRequest request) {
        UserDto created = userService.create(request);
        return ResponseEntity.created(URI.create("/api/users/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    public UserDto update(@PathVariable Long id, @Valid @RequestBody UserRequest request) {
        return userService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        userService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/profile")
    public ProfileDto getProfile(@PathVariable Long id) {
        return userService.getProfile(id);
    }

    @GetMapping("/{id}/enrollments")
    public List<EnrollmentDto> getEnrollments(@PathVariable Long id) {
        userService.requireById(id);
        return enrollmentService.listByStudent(id);
    }

    @GetMapping("/{id}/submissions")
    public List<SubmissionDto> getSubmissions(@PathVariable Long id) {
        userService.requireById(id);
        return assignmentService.listByStudent(id);
    }

    @GetMapping("/{id}/quiz-results")
    public List<QuizResultDto> getQuizResults(@PathVariable Long id) {
        userService.requireById(id);
        return quizService.listByStudent(id);
    }
}
