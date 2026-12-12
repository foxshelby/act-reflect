package com.actreflect.decision.app;

import com.actreflect.decision.domain.Side;
import com.actreflect.decision.domain.ThesisTag;

/** 记一条决策要什么。金额已换算成整数。 */
public record NewDecision(
        String instrumentCode,
        String instrumentName,
        Side side,
        Long entryPriceMilli,
        Long quantityMilli,
        String reason,
        ThesisTag thesisTag) {
}
