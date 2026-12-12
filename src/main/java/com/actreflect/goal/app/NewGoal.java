package com.actreflect.goal.app;

import com.actreflect.goal.domain.Domain;
import com.actreflect.goal.domain.GoalRole;
import com.actreflect.goal.domain.MetricKey;

import java.time.LocalDate;

/**
 * 新建目标时用户提供的东西。基线值允许为空——那意味着先存草稿，等量出起点再激活。
 */
public record NewGoal(
        Domain domain,
        GoalRole role,
        String title,
        MetricKey metricKey,
        Long baselineMilli,
        Long targetMilli,
        LocalDate dueOn) {
}
