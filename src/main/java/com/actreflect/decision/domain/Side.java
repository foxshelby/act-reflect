package com.actreflect.decision.domain;

public enum Side {
    BUY("买入"),
    SELL("卖出");

    private final String label;

    Side(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
