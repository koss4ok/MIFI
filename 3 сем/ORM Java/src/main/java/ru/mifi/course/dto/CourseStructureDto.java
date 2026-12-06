package ru.mifi.course.dto;

import java.util.List;

public record CourseStructureDto(CourseDto course, List<ModuleDto> modules) {
}
