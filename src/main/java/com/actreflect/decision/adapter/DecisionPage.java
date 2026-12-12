package com.actreflect.decision.adapter;

import java.util.List;

/** 页面 DTO：数字、日期、文案都在这儿定型，模板只负责摆放。 */
public record DecisionPage(List<Card> cards, List<Stat> stats) {

    public record Card(
            String id,
            String code,
            String name,
            String sideLabel,
            String entry,
            String quantity,
            String reason,
            String tagLabel,
            String createdDay,
            boolean reviewed,
            String quadrantLabel,
            String quadrantGloss,
            String reviewLine,
            String latestNote,
            int reviewCount) {
    }

    public record Stat(String label, String gloss, int count) {
    }
}
