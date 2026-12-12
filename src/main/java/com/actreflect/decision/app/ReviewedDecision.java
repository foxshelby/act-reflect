package com.actreflect.decision.app;

import com.actreflect.decision.domain.Decision;
import com.actreflect.decision.domain.DecisionReview;
import com.actreflect.decision.domain.Quadrant;
import com.actreflect.decision.domain.QuadrantRule;

/**
 * 一条决策 + 它最近一次回看。象限只认最近一次——
 * 第二次回看常常比第一次有价值，但「现在怎么看」只有一个答案。
 */
public record ReviewedDecision(Decision decision, DecisionReview latestReview, int reviewCount) {

    public boolean reviewed() {
        return latestReview != null;
    }

    /** 没回看过就没有象限；不猜、不打默认值。 */
    public Quadrant quadrant() {
        if (latestReview == null) {
            return null;
        }
        return QuadrantRule.judge(
                decision.side(),
                decision.entryPriceMilli(),
                latestReview.currentPriceMilli(),
                latestReview.thesisHeld());
    }
}
