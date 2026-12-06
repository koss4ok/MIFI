package ru.mifi.course.web;

import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.mifi.course.dto.LessonDto;
import ru.mifi.course.dto.LessonRequest;
import ru.mifi.course.dto.ModuleDto;
import ru.mifi.course.dto.ModuleRequest;
import ru.mifi.course.service.CourseService;

@RestController
@RequestMapping("/api")
public class ModuleController {

    private final CourseService courseService;

    public ModuleController(CourseService courseService) {
        this.courseService = courseService;
    }

    @GetMapping("/modules/{moduleId}")
    public ModuleDto getModule(@PathVariable Long moduleId) {
        return courseService.getModule(moduleId);
    }

    @PutMapping("/modules/{moduleId}")
    public ModuleDto updateModule(@PathVariable Long moduleId,
                                  @Valid @RequestBody ModuleRequest request) {
        return courseService.updateModule(moduleId, request);
    }

    @DeleteMapping("/modules/{moduleId}")
    public ResponseEntity<Void> deleteModule(@PathVariable Long moduleId) {
        courseService.deleteModule(moduleId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/modules/{moduleId}/lessons")
    public ResponseEntity<LessonDto> addLesson(@PathVariable Long moduleId,
                                               @Valid @RequestBody LessonRequest request) {
        LessonDto created = courseService.addLesson(moduleId, request);
        return ResponseEntity.created(URI.create("/api/lessons/" + created.id())).body(created);
    }

    @GetMapping("/lessons/{lessonId}")
    public LessonDto getLesson(@PathVariable Long lessonId) {
        return courseService.getLesson(lessonId);
    }

    @PutMapping("/lessons/{lessonId}")
    public LessonDto updateLesson(@PathVariable Long lessonId,
                                  @Valid @RequestBody LessonRequest request) {
        return courseService.updateLesson(lessonId, request);
    }

    @DeleteMapping("/lessons/{lessonId}")
    public ResponseEntity<Void> deleteLesson(@PathVariable Long lessonId) {
        courseService.deleteLesson(lessonId);
        return ResponseEntity.noContent().build();
    }
}
