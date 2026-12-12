package com.actreflect.body.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BarbellTest {

    private final Barbell barbell = new Barbell(20_000L);

    @Test
    void total_is_two_sides_plus_the_bar() {
        assertThat(barbell.total(40_000L)).isEqualTo(100_000L);
    }

    @Test
    void an_empty_bar_is_just_the_bar() {
        assertThat(barbell.total(0L)).isEqualTo(20_000L);
    }

    @Test
    void half_plates_do_not_get_lost() {
        assertThat(barbell.total(1_250L)).isEqualTo(22_500L);
    }

    @Test
    void a_15kg_bar_changes_the_total_without_touching_history() {
        Barbell lightBar = new Barbell(15_000L);

        assertThat(lightBar.total(40_000L)).isEqualTo(95_000L);
        assertThat(barbell.total(40_000L)).isEqualTo(100_000L);
    }
}
