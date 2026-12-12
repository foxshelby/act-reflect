package com.actreflect.decision.domain;

/** 回看时：当初的理由还成立吗？「说不清」也留着——它是真实答案之一。 */
public enum ThesisHeld {
    YES("还成立"),
    NO("已经破了"),
    UNCLEAR("说不清");

    private final String label;

    ThesisHeld(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
