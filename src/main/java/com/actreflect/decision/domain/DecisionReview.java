package com.actreflect.decision.domain;

import java.time.Instant;
import java.time.LocalDate;

/**
 * 一次回看。一条决策可以有多条——第二次回看常常比第一次有价值，
 * 所以「回看」不等于「关闭」。
 */
public record DecisionReview(
        String id,
        String decisionId,
        long currentPriceMilli,
        ThesisHeld thesisHeld,
        String note,
        LocalDate reviewedOn,
        Instant createdAt) {
}
