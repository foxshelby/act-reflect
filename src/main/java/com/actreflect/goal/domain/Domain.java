package com.actreflect.goal.domain;

public enum Domain {

    BODY("身体"),
    FINANCE("财务");

    private final String label;

    Domain(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
