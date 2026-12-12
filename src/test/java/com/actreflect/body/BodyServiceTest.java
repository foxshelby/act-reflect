package com.actreflect.body;

import com.actreflect.TestProps;
import com.actreflect.body.app.BodyService;
import com.actreflect.body.app.WorkoutDraft;
import com.actreflect.body.domain.BodyReading;
import com.actreflect.body.domain.Exercise;
import com.actreflect.body.domain.MetricKind;
import com.actreflect.body.domain.WeeklyTop;
import com.actreflect.body.domain.Workout;
import com.actreflect.shared.RuleViolation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class BodyServiceTest {

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        TestProps.apply(registry);
    }

    @Autowired
    BodyService body;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    Clock clock;

    private LocalDate today;
    private LocalDate monday;

    @BeforeEach
    void setUp() {
        jdbc.sql("delete from workout").update();
        jdbc.sql("delete from body_metric").update();
        today = LocalDate.now(clock);
        monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private Workout lift(Exercise exercise, LocalDate on, long perSide, int reps) {
        return body.recordWorkout(new WorkoutDraft(on, exercise, perSide, reps, 3, null));
    }

    // ---- 体测量 ----

    @Test
    void a_measurement_comes_back_as_the_latest() {
        body.recordMetric(MetricKind.WAIST, "92.5", today.minusDays(3).toString(), null);
        body.recordMetric(MetricKind.WAIST, "91.8", today.toString(), null);

        BodyReading latest = body.latest(MetricKind.WAIST).orElseThrow();

        assertThat(latest.valueMilli()).isEqualTo(91_800L);
        assertThat(latest.measuredOn()).isEqualTo(today);
        assertThat(body.recent(MetricKind.WAIST, 5)).hasSize(2);
    }

    @Test
    void an_impossible_waist_is_refused_with_the_number_echoed() {
        assertThatThrownBy(() -> body.recordMetric(MetricKind.WAIST, "925", today.toString(), null))
                .isInstanceOf(RuleViolation.class)
                .hasMessageContaining("925")
                .hasMessageContaining("不像真的");
    }

    @Test
    void a_future_measurement_is_refused() {
        assertThatThrownBy(() -> body.recordMetric(MetricKind.WEIGHT, "75", today.plusDays(1).toString(), null))
                .isInstanceOf(RuleViolation.class)
                .hasMessageContaining("未来");
    }

    // ---- 训练 ----

    @Test
    void total_weight_is_simply_two_sides_plus_the_bar() {
        Workout workout = lift(Exercise.SQUAT, today, 40_000L, 5);

        assertThat(workout.totalMilli()).isEqualTo(100_000L);
    }

    @Test
    void same_day_two_exercises_counts_as_one_session() {
        lift(Exercise.SQUAT, today, 40_000L, 5);
        lift(Exercise.BENCH, today, 20_000L, 5);

        assertThat(body.sessionsInLast(28)).isEqualTo(1);
    }

    @Test
    void four_flat_weeks_of_squat_trigger_the_note() {
        lift(Exercise.SQUAT, monday, 40_000L, 5);
        lift(Exercise.SQUAT, monday.minusWeeks(1), 40_000L, 5);
        lift(Exercise.SQUAT, monday.minusWeeks(2), 40_000L, 5);
        lift(Exercise.SQUAT, monday.minusWeeks(3), 40_000L, 5);

        List<WeeklyTop> tops = body.weeklyTops(Exercise.SQUAT, 4);

        assertThat(tops).hasSize(4);
        assertThat(tops).allMatch(WeeklyTop::hasData);
        assertThat(body.stalled(Exercise.SQUAT)).isTrue();
    }

    @Test
    void adding_weight_one_week_clears_the_note() {
        lift(Exercise.SQUAT, monday, 45_000L, 5);
        lift(Exercise.SQUAT, monday.minusWeeks(1), 42_500L, 5);
        lift(Exercise.SQUAT, monday.minusWeeks(2), 40_000L, 5);
        lift(Exercise.SQUAT, monday.minusWeeks(3), 40_000L, 5);

        assertThat(body.stalled(Exercise.SQUAT)).isFalse();
    }

    @Test
    void bench_sessions_do_not_count_as_squat_progress() {
        lift(Exercise.BENCH, monday, 60_000L, 5);
        lift(Exercise.BENCH, monday.minusWeeks(1), 60_000L, 5);
        lift(Exercise.BENCH, monday.minusWeeks(2), 60_000L, 5);
        lift(Exercise.BENCH, monday.minusWeeks(3), 60_000L, 5);

        assertThat(body.weeklyTops(Exercise.SQUAT, 4)).noneMatch(WeeklyTop::hasData);
        assertThat(body.stalled(Exercise.SQUAT)).isFalse();
    }

    @Test
    void a_deleted_workout_leaves_the_statistics() {
        Workout workout = lift(Exercise.SQUAT, monday, 40_000L, 5);
        assertThat(body.sessionsInLast(28)).isEqualTo(1);

        body.deleteWorkout(workout.id());

        assertThat(body.sessionsInLast(28)).isZero();
        assertThat(body.recentWorkouts(10)).isEmpty();
        assertThat(body.weeklyTops(Exercise.SQUAT, 4)).noneMatch(WeeklyTop::hasData);
    }

    @Test
    void nothing_recorded_means_no_verdict() {
        assertThat(body.stalled(Exercise.SQUAT)).isFalse();
    }

    @Test
    void reps_outside_one_to_thirty_are_refused() {
        assertThatThrownBy(() -> lift(Exercise.SQUAT, today, 40_000L, 0))
                .isInstanceOf(RuleViolation.class)
                .hasMessageContaining("1–30");
    }

    @Test
    void a_future_workout_is_refused() {
        assertThatThrownBy(() -> lift(Exercise.SQUAT, today.plusDays(1), 40_000L, 5))
                .isInstanceOf(RuleViolation.class)
                .hasMessageContaining("未来");
    }
}
