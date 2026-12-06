package ru.mifi.course.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class QuizScoringTest {

    @Test
    void emptyQuizGivesZeroPercent() {
        assertThat(QuizScoring.percent(0, 0)).isZero();
    }

    @Test
    void convertsCorrectAnswersToPercent() {
        assertThat(QuizScoring.percent(3, 4)).isEqualTo(75);
        assertThat(QuizScoring.percent(1, 3)).isEqualTo(33);
    }

    @Test
    void outOfRangeValuesAreClamped() {
        assertThat(QuizScoring.percent(5, 3)).isEqualTo(100);
        assertThat(QuizScoring.percent(-2, 3)).isZero();
    }

    @Test
    void passThresholdIsSixtyPercent() {
        assertThat(QuizScoring.passed(60)).isTrue();
        assertThat(QuizScoring.passed(59)).isFalse();
    }
}
