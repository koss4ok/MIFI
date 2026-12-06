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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.mifi.course.dto.QuestionRequest;
import ru.mifi.course.dto.QuizDto;
import ru.mifi.course.dto.QuizRequest;
import ru.mifi.course.dto.QuizResultDto;
import ru.mifi.course.dto.TakeQuizRequest;
import ru.mifi.course.dto.TakeQuizResultDto;
import ru.mifi.course.service.CourseService;
import ru.mifi.course.service.QuizService;

@RestController
@RequestMapping("/api")
public class QuizController {

    private final QuizService quizService;
    private final CourseService courseService;

    public QuizController(QuizService quizService, CourseService courseService) {
        this.quizService = quizService;
        this.courseService = courseService;
    }

    @GetMapping("/modules/{moduleId}/quizzes")
    public List<QuizDto> listByModule(@PathVariable Long moduleId) {
        return quizService.listByModule(moduleId);
    }

    @GetMapping("/quizzes/{id}")
    public QuizDto findById(@PathVariable Long id) {
        return quizService.findById(id);
    }

    @PostMapping("/modules/{moduleId}/quizzes")
    public ResponseEntity<QuizDto> create(@PathVariable Long moduleId,
                                          @Valid @RequestBody QuizRequest request) {
        QuizDto created = quizService.create(moduleId, request);
        return ResponseEntity.created(URI.create("/api/quizzes/" + created.id())).body(created);
    }

    @DeleteMapping("/quizzes/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        quizService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/quizzes/{id}/questions")
    public QuizDto addQuestion(@PathVariable Long id,
                               @Valid @RequestBody QuestionRequest request) {
        return quizService.addQuestion(id, request);
    }

    @PostMapping("/quizzes/{id}/take")
    public TakeQuizResultDto takeQuiz(@PathVariable Long id,
                                      @RequestParam Long studentId,
                                      @Valid @RequestBody TakeQuizRequest request) {
        return quizService.takeQuiz(id, studentId, request.answers());
    }

    @GetMapping("/quizzes/{id}/results")
    public List<QuizResultDto> results(@PathVariable Long id) {
        return quizService.listByQuiz(id);
    }

    @GetMapping("/courses/{courseId}/quiz-results")
    public List<QuizResultDto> resultsByCourse(@PathVariable Long courseId) {
        courseService.requireCourse(courseId);
        return quizService.listByCourse(courseId);
    }
}
