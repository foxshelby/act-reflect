package com.actreflect.body.adapter;

import com.actreflect.body.app.BodyStore;
import com.actreflect.body.domain.BodyReading;
import com.actreflect.body.domain.Exercise;
import com.actreflect.body.domain.MetricKind;
import com.actreflect.body.domain.Workout;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * V1 建好的表直接用，列名照 V1 的：{@code body_metric.metric / measured_at}、
 * {@code workout.main_lift / load_milli}。
 *
 * <p>{@code measured_at} 里存的是日期字符串（{@code 2026-12-12}），因为这一版只记「哪天量的」。
 * 读的时候取前 10 位，将来若改存完整时间戳也不会读崩。
 *
 * <p>{@code workout.load_milli} 存<b>总重</b>（含杠铃）。单边片重只存在于表单和 service 的入参里，
 * 换算是「当时配置」的一次性动作。
 */
@Repository
public class JdbcBodyStore implements BodyStore {

    private static final String WORKOUT_SELECT = """
            select id, performed_on, main_lift, load_milli, reps, sets, note
            from workout
            where deleted_at is null
            """;

    private final JdbcClient jdbc;

    public JdbcBodyStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void insertMetric(BodyReading reading) {
        jdbc.sql("""
                        insert into body_metric (id, metric, value_milli, measured_at, note, created_at, deleted_at)
                        values (:id, :metric, :value, :day, :note, :createdAt, null)
                        """)
                .param("id", reading.id())
                .param("metric", reading.kind().name())
                .param("value", reading.valueMilli())
                .param("day", reading.measuredOn().toString())
                .param("note", reading.note())
                .param("createdAt", Instant.now().toString())
                .update();
    }

    @Override
    public Optional<BodyReading> latestMetric(MetricKind kind) {
        return recentMetrics(kind, 1).stream().findFirst();
    }

    @Override
    public List<BodyReading> recentMetrics(MetricKind kind, int limit) {
        return jdbc.sql("""
                        select id, metric, value_milli, measured_at, note
                        from body_metric
                        where metric = :metric and deleted_at is null
                        order by measured_at desc, created_at desc
                        limit :n
                        """)
                .param("metric", kind.name())
                .param("n", limit)
                .query(READING)
                .list();
    }

    @Override
    public void insertWorkout(Workout workout) {
        jdbc.sql("""
                        insert into workout
                            (id, performed_on, main_lift, load_milli, reps, sets, note, created_at, deleted_at)
                        values (:id, :day, :lift, :load, :reps, :sets, :note, :createdAt, null)
                        """)
                .param("id", workout.id())
                .param("day", workout.performedOn().toString())
                .param("lift", workout.mainLift().name())
                .param("load", workout.totalMilli())
                .param("reps", workout.reps())
                .param("sets", workout.sets())
                .param("note", workout.note())
                .param("createdAt", Instant.now().toString())
                .update();
    }

    @Override
    public List<Workout> recentWorkouts(int limit) {
        return jdbc.sql(WORKOUT_SELECT + " order by performed_on desc, created_at desc limit :n")
                .param("n", limit)
                .query(WORKOUT)
                .list();
    }

    @Override
    public List<Workout> workoutsSince(LocalDate since) {
        return jdbc.sql(WORKOUT_SELECT + " and performed_on >= :since order by performed_on desc")
                .param("since", since.toString())
                .query(WORKOUT)
                .list();
    }

    @Override
    public void softDeleteWorkout(String id, Instant at) {
        jdbc.sql("update workout set deleted_at = :at where id = :id and deleted_at is null")
                .param("at", at.toString())
                .param("id", id)
                .update();
    }

    private static final RowMapper<BodyReading> READING = (rs, rowNum) ->
            new BodyReading(
                    rs.getString("id"),
                    MetricKind.valueOf(rs.getString("metric")),
                    rs.getLong("value_milli"),
                    LocalDate.parse(rs.getString("measured_at").substring(0, 10)),
                    rs.getString("note"));

    private static final RowMapper<Workout> WORKOUT = (rs, rowNum) ->
            new Workout(
                    rs.getString("id"),
                    LocalDate.parse(rs.getString("performed_on")),
                    Exercise.valueOf(rs.getString("main_lift")),
                    rs.getLong("load_milli"),
                    nullableInt(rs.getObject("reps")),
                    nullableInt(rs.getObject("sets")),
                    rs.getString("note"));

    private static Integer nullableInt(Object value) {
        return value == null ? null : ((Number) value).intValue();
    }
}
