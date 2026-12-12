package com.actreflect.body.domain;

import java.time.LocalDate;

/**
 * 一周的最高负荷。{@code topMilli} 为 null 表示那一周没有训练记录——
 * 缺数据不等于没进步，所以缺的那一周不参与判断。
 */
public record WeeklyTop(LocalDate weekStart, Long topMilli) {

    public boolean hasData() {
        return topMilli != null;
    }
}
