package ru.mifi.course.web;

import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.mifi.course.dto.ReviewDto;
import ru.mifi.course.dto.ReviewRequest;
import ru.mifi.course.service.CourseService;
import ru.mifi.course.service.ReviewService;

@RestController
@RequestMapping("/api")
public class ReviewController {

    private final ReviewService reviewService;
    private final CourseService courseService;

    public ReviewController(ReviewService reviewService, CourseService courseService) {
        this.reviewService = reviewService;
        this.courseService = courseService;
    }

    @GetMapping("/courses/{courseId}/reviews")
    public List<ReviewDto> listByCourse(@PathVariable Long courseId) {
        courseService.requireCourse(courseId);
        return reviewService.listByCourse(courseId);
    }

    @GetMapping("/users/{studentId}/reviews")
    public List<ReviewDto> listByStudent(@PathVariable Long studentId) {
        return reviewService.listByStudent(studentId);
    }

    @PostMapping("/courses/{courseId}/reviews")
    public ResponseEntity<ReviewDto> create(@PathVariable Long courseId,
                                            @RequestParam Long studentId,
                                            @Valid @RequestBody ReviewRequest request) {
        ReviewDto created = reviewService.create(courseId, studentId,
                request.rating(), request.comment());
        return ResponseEntity.created(URI.create("/api/reviews/" + created.id())).body(created);
    }
}
