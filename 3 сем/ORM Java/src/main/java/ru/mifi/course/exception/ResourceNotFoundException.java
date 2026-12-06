package ru.mifi.course.exception;

/**
 * Выбрасывается, когда запрошенный ресурс отсутствует в базе данных.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
