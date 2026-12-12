package com.actreflect.decision.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class QuadrantRuleTest {

    private static final long TEN = 10_000L;

    @Test
    void buy_and_up_and_thesis_held_is_right() {
        assertThat(QuadrantRule.judge(Side.BUY, TEN, 11_000L, ThesisHeld.YES)).isEqualTo(Quadrant.RIGHT);
    }

    @Test
    void buy_and_up_but_thesis_broke_is_lucky() {
        assertThat(QuadrantRule.judge(Side.BUY, TEN, 11_000L, ThesisHeld.NO)).isEqualTo(Quadrant.LUCKY);
        assertThat(QuadrantRule.judge(Side.BUY, TEN, 11_000L, ThesisHeld.UNCLEAR)).isEqualTo(Quadrant.LUCKY);
    }

    @Test
    void buy_and_down_but_thesis_held_is_unlucky() {
        assertThat(QuadrantRule.judge(Side.BUY, TEN, 9_000L, ThesisHeld.YES)).isEqualTo(Quadrant.UNLUCKY);
    }

    @Test
    void buy_and_down_and_thesis_broke_is_wrong() {
        assertThat(QuadrantRule.judge(Side.BUY, TEN, 9_000L, ThesisHeld.NO)).isEqualTo(Quadrant.WRONG);
        assertThat(QuadrantRule.judge(Side.BUY, TEN, 9_000L, ThesisHeld.UNCLEAR)).isEqualTo(Quadrant.WRONG);
    }

    @Test
    void flat_return_counts_as_not_made_money() {
        assertThat(QuadrantRule.judge(Side.BUY, TEN, TEN, ThesisHeld.YES)).isEqualTo(Quadrant.UNLUCKY);
        assertThat(QuadrantRule.judge(Side.BUY, TEN, TEN, ThesisHeld.NO)).isEqualTo(Quadrant.WRONG);
    }

    @Test
    void sell_flips_the_direction() {
        assertThat(QuadrantRule.judge(Side.SELL, TEN, 9_000L, ThesisHeld.YES)).isEqualTo(Quadrant.RIGHT);
        assertThat(QuadrantRule.judge(Side.SELL, TEN, 11_000L, ThesisHeld.YES)).isEqualTo(Quadrant.UNLUCKY);
        assertThat(QuadrantRule.judge(Side.SELL, TEN, 9_000L, ThesisHeld.NO)).isEqualTo(Quadrant.LUCKY);
    }

    @Test
    void entry_price_must_be_positive() {
        assertThatThrownBy(() -> QuadrantRule.judge(Side.BUY, 0L, 1_000L, ThesisHeld.YES))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
