package ru.mifi.course.web;

import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.mifi.course.dto.LessonDto;
import ru.mifi.course.dto.LessonRequest;
import ru.mifi.course.service.CourseService;

@RestController
@RequestMapping("/api/modules")
public class ModuleController {

    private final CourseService courseService;

    public ModuleController(CourseService courseService) {
        this.courseService = courseService;
    }

    @PostMapping("/{moduleId}/lessons")
    public ResponseEntity<LessonDto> addLesson(@PathVariable Long moduleId,
                                               @Valid @RequestBody LessonRequest request) {
        LessonDto created = courseService.addLesson(moduleId, request);
        return ResponseEntity.created(URI.create("/api/lessons/" + created.id())).body(created);
    }
}
