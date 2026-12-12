package com.actreflect.goal.domain;

public enum GoalStatus {

    DRAFT("草稿"),
    ACTIVE("进行中"),
    CLOSED("已关闭");

    private final String label;

    GoalStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
