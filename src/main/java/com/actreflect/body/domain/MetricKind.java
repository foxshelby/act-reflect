package com.actreflect.body.domain;

public enum MetricKind {

    WEIGHT("体重", "kg"),
    WAIST("腰围", "cm");

    private final String label;
    private final String unit;

    MetricKind(String label, String unit) {
        this.label = label;
        this.unit = unit;
    }

    public String getLabel() {
        return label;
    }

    public String getUnit() {
        return unit;
    }
}
