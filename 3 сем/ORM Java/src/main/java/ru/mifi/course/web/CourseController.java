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
import ru.mifi.course.dto.CourseDto;
import ru.mifi.course.dto.CourseRequest;
import ru.mifi.course.dto.CourseStructureDto;
import ru.mifi.course.dto.LessonDto;
import ru.mifi.course.dto.ModuleDto;
import ru.mifi.course.dto.ModuleRequest;
import ru.mifi.course.service.CourseService;

@RestController
@RequestMapping("/api/courses")
public class CourseController {

    private final CourseService courseService;

    public CourseController(CourseService courseService) {
        this.courseService = courseService;
    }

    @GetMapping
    public List<CourseDto> findAll() {
        return courseService.findAll();
    }

    @GetMapping("/{id}")
    public CourseDto findById(@PathVariable Long id) {
        return courseService.findById(id);
    }

    @GetMapping("/{id}/structure")
    public CourseStructureDto getStructure(@PathVariable Long id) {
        return courseService.findStructure(id);
    }

    @PostMapping
    public ResponseEntity<CourseDto> create(@Valid @RequestBody CourseRequest request) {
        CourseDto created = courseService.create(request);
        return ResponseEntity.created(URI.create("/api/courses/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    public CourseDto update(@PathVariable Long id, @Valid @RequestBody CourseRequest request) {
        return courseService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        courseService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/modules")
    public ResponseEntity<ModuleDto> addModule(@PathVariable Long id,
                                               @Valid @RequestBody ModuleRequest request) {
        ModuleDto created = courseService.addModule(id, request);
        return ResponseEntity.created(URI.create("/api/modules/" + created.id())).body(created);
    }
}
