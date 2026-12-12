package com.actreflect.body.domain;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class StallRuleTest {

    private static final LocalDate W1 = LocalDate.of(2026, 11, 16);
    private static final LocalDate W2 = W1.plusWeeks(1);
    private static final LocalDate W3 = W1.plusWeeks(2);
    private static final LocalDate W4 = W1.plusWeeks(3);

    private static List<WeeklyTop> of(Long w1, Long w2, Long w3, Long w4) {
        return List.of(new WeeklyTop(W1, w1), new WeeklyTop(W2, w2), new WeeklyTop(W3, w3), new WeeklyTop(W4, w4));
    }

    @Test
    void four_identical_weeks_is_flat() {
        assertThat(StallRule.flat(of(100_000L, 100_000L, 100_000L, 100_000L))).isTrue();
    }

    @Test
    void a_steady_decline_is_also_flat() {
        assertThat(StallRule.flat(of(105_000L, 102_500L, 100_000L, 100_000L))).isTrue();
    }

    @Test
    void one_increase_in_the_middle_breaks_the_verdict() {
        assertThat(StallRule.flat(of(100_000L, 105_000L, 100_000L, 100_000L))).isFalse();
    }

    @Test
    void a_missing_week_means_no_verdict() {
        assertThat(StallRule.flat(of(100_000L, null, 100_000L, 100_000L))).isFalse();
    }

    @Test
    void three_weeks_is_not_enough() {
        assertThat(StallRule.flat(List.of(
                new WeeklyTop(W1, 100_000L),
                new WeeklyTop(W2, 100_000L),
                new WeeklyTop(W3, 100_000L)))).isFalse();
    }

    @Test
    void only_the_last_four_weeks_count() {
        List<WeeklyTop> longer = List.of(
                new WeeklyTop(W1.minusWeeks(1), 90_000L),
                new WeeklyTop(W1, 100_000L),
                new WeeklyTop(W2, 100_000L),
                new WeeklyTop(W3, 100_000L),
                new WeeklyTop(W4, 100_000L));

        assertThat(StallRule.flat(longer)).isTrue();
    }

    @Test
    void an_upward_week_keeps_it_quiet() {
        assertThat(StallRule.flat(of(100_000L, 100_000L, 100_000L, 102_500L))).isFalse();
    }
}
