package com.actreflect.body.app;

import com.actreflect.body.domain.BodyReading;
import com.actreflect.body.domain.MetricKind;
import com.actreflect.body.domain.Workout;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * 身体域的存储端口。没有「更新」——录错了就软删重录，
 * 这样任何时候翻历史都能看见「这条是录错的」，而不是数据凭空变了。
 */
public interface BodyStore {

    void insertMetric(BodyReading reading);

    Optional<BodyReading> latestMetric(MetricKind kind);

    List<BodyReading> recentMetrics(MetricKind kind, int limit);

    void insertWorkout(Workout workout);

    List<Workout> recentWorkouts(int limit);

    /** 含 since 当天起的所有训练，用于周最高负荷与周次数统计。 */
    List<Workout> workoutsSince(LocalDate since);

    void softDeleteWorkout(String id, Instant at);
}
