package com.actreflect.goal.domain;

/**
 * 一个目标盯的必须是同一个数、同一个方向。指标决定单位和所属域，
 * 目标域必须和指标域一致，否则「腰围降到 85」这种话没法度量。
 */
public enum MetricKey {

    BODY_SQUAT_LOAD(Domain.BODY, "主项负荷", "kg"),
    BODY_WAIST(Domain.BODY, "腰围", "cm"),
    BODY_WEEKLY_SESSIONS(Domain.BODY, "每周训练次数", "次/周"),
    FINANCE_HIT_RATE(Domain.FINANCE, "判断命中率", "%"),
    FINANCE_REVIEW_COVERAGE(Domain.FINANCE, "回看覆盖率", "条/月");

    private final Domain domain;
    private final String label;
    private final String unit;

    MetricKey(Domain domain, String label, String unit) {
        this.domain = domain;
        this.label = label;
        this.unit = unit;
    }

    public Domain getDomain() {
        return domain;
    }

    public String getLabel() {
        return label;
    }

    public String getUnit() {
        return unit;
    }

    public static MetricKey of(String name) {
        for (MetricKey key : values()) {
            if (key.name().equals(name)) {
                return key;
            }
        }
        throw new IllegalArgumentException("未知指标：" + name);
    }
}
