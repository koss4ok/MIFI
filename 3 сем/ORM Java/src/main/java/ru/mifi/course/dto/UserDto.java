package ru.mifi.course.dto;

import ru.mifi.course.entity.Role;

public record UserDto(Long id, String name, String email, Role role) {
}
