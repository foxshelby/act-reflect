package com.actreflect.decision.app;

import com.actreflect.decision.domain.ThesisHeld;

import java.time.LocalDate;

/** 回看一次要什么。 */
public record NewReview(
        Long currentPriceMilli,
        ThesisHeld thesisHeld,
        String note,
        LocalDate reviewedOn) {
}
