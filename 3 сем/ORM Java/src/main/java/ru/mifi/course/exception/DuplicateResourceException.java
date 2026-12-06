package ru.mifi.course.exception;

/**
 * Выбрасывается при нарушении уникальности или повторной операции.
 */
public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}
