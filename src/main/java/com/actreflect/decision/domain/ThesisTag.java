package com.actreflect.decision.domain;

/** 当时为什么买/卖。选不出来就别记——这条字段的价值全在「事后能对照」。 */
public enum ThesisTag {
    FUNDAMENTAL("业绩"),
    TECHNICAL("技术形态"),
    EVENT("事件驱动"),
    HERD("跟风"),
    GUT("直觉");

    private final String label;

    ThesisTag(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
