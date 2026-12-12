package com.actreflect.goal.domain;

/**
 * 主攻：当前真正在推的那一个，最多 1 个。
 * 副攻：同时可以存在 1 个，最少维护，只保证不断线。
 */
public enum GoalRole {

    PRIMARY("主攻"),
    SUPPORTING("副攻");

    private final String label;

    GoalRole(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
