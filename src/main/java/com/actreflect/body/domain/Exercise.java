package com.actreflect.body.domain;

/**
 * 只收杠铃动作。不是看不起哑铃，是「总重」这个数对杠铃才有确定含义：
 * 两边片一样重，总重 = 2 × 单边 + 杠铃。
 */
public enum Exercise {

    SQUAT("深蹲"),
    BENCH("卧推"),
    DEADLIFT("硬拉"),
    ROW("划船"),
    OHP("推举");

    private final String label;

    Exercise(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public String getUnit() {
        return "kg";
    }
}
