package ru.mifi.course.service;

/**
 * Чистая логика подсчёта результата теста, вынесенная для юнит-тестирования.
 */
public final class QuizScoring {

    /** Процент правильных ответов, начиная с которого тест считается сданным. */
    public static final int PASS_THRESHOLD = 60;

    private QuizScoring() {
    }

    /**
     * Переводит число правильных ответов в процент (0–100).
     * Пустой тест даёт 0 %, чтобы не делить на ноль.
     */
    public static int percent(int correctAnswers, int totalQuestions) {
        if (totalQuestions <= 0) {
            return 0;
        }
        int bounded = Math.max(0, Math.min(correctAnswers, totalQuestions));
        return (int) Math.round(100.0 * bounded / totalQuestions);
    }

    public static boolean passed(int percent) {
        return percent >= PASS_THRESHOLD;
    }
}
