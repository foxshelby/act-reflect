package com.actreflect.goal.domain;

import java.time.Instant;
import java.time.LocalDate;

/**
 * 一个可度量的目标：盯哪个数、从哪出发、到哪算成。
 *
 * <p>不变量：baselineMilli 为 null 时状态只能是 DRAFT；同一 role 同时最多一个 ACTIVE。
 * 两条都在数据库里有约束，这里不重复实现，只提供创建入口。
 */
public record Goal(
        String id,
        Domain domain,
        GoalRole role,
        String title,
        MetricKey metricKey,
        String unit,
        Long baselineMilli,
        Long targetMilli,
        Instant startedAt,
        LocalDate dueOn,
        GoalStatus status,
        String closedReason,
        Instant createdAt,
        Instant deletedAt) {

    public static Goal draft(String id,
                             Domain domain,
                             GoalRole role,
                             String title,
                             MetricKey metricKey,
                             Long baselineMilli,
                             Long targetMilli,
                             LocalDate dueOn,
                             Instant createdAt) {
        return new Goal(id, domain, role, title, metricKey, metricKey.getUnit(),
                baselineMilli, targetMilli, null, dueOn, GoalStatus.DRAFT, null, createdAt, null);
    }

    public boolean isActive() {
        return status == GoalStatus.ACTIVE;
    }

    public boolean isClosed() {
        return status == GoalStatus.CLOSED;
    }

    public boolean isDraft() {
        return status == GoalStatus.DRAFT;
    }

    public boolean hasBaseline() {
        return baselineMilli != null;
    }
}
