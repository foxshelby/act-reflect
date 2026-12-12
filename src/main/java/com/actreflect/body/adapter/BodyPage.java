package com.actreflect.body.adapter;

import java.util.List;

/**
 * 页面 DTO。数字已经格式化成字符串——模板里不再做算术，
 * 免得 Thymeleaf 表达式里出现第二个换算口径。
 */
public record BodyPage(
        MetricCard weight,
        MetricCard waist,
        List<WorkoutRow> workouts,
        List<WeekRow> weeks,
        boolean stalled,
        int sessions) {

    public record MetricCard(String label, String unit, String value, String day, boolean has, List<ReadingRow> recent) {
    }

    public record ReadingRow(String value, String day) {
    }

    public record WorkoutRow(String id, String day, String exercise, String detail, String top) {
    }

    public record WeekRow(String label, String top, boolean has) {
    }
}
