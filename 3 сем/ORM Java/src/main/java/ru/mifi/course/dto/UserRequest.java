package ru.mifi.course.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import ru.mifi.course.entity.Role;

public record UserRequest(
        @NotBlank(message = "Имя не должно быть пустым") String name,
        @NotBlank(message = "Email обязателен") @Email(message = "Некорректный email") String email,
        @NotNull(message = "Роль обязательна") Role role,
        String bio,
        String avatarUrl) {
}
