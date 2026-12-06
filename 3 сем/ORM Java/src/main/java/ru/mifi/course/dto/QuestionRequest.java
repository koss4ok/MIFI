package ru.mifi.course.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import ru.mifi.course.entity.QuestionType;

public record QuestionRequest(
        @NotBlank(message = "Текст вопроса не должен быть пустым") String text,
        @NotNull(message = "Тип вопроса обязателен") QuestionType type,
        List<OptionRequest> options) {

    public record OptionRequest(
            @NotBlank(message = "Текст варианта ответа не должен быть пустым") String text,
            boolean correct) {
    }
}
