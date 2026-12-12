package com.actreflect.body.app;

import com.actreflect.body.domain.Barbell;
import com.actreflect.body.domain.BodyReading;
import com.actreflect.body.domain.Exercise;
import com.actreflect.body.domain.MetricKind;
import com.actreflect.body.domain.StallRule;
import com.actreflect.body.domain.WeeklyTop;
import com.actreflect.body.domain.Workout;
import com.actreflect.shared.AppProperties;
import com.actreflect.shared.Ids;
import com.actreflect.shared.RuleViolation;
import com.actreflect.shared.Scaled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class BodyService {

    private static final int MAX_SETS = 12;

    private final BodyStore store;
    private final Clock clock;
    private final Barbell barbell;

    public BodyService(BodyStore store, Clock clock, AppProperties props) {
        this.store = store;
        this.clock = clock;
        this.barbell = new Barbell(Scaled.toMilli(props.barbell()));
    }

    // ---- 体测量 ----

    public BodyReading recordMetric(MetricKind kind, String rawValue, String rawDate, String note) {
        long value = Scaled.parseRequired(rawValue, kind.getLabel());
        checkRange(kind, value);

        LocalDate measuredOn = parseDate(rawDate, LocalDate.now(clock));
        if (measuredOn.isAfter(LocalDate.now(clock))) {
            throw new RuleViolation("还不能记未来的" + kind.getLabel());
        }

        BodyReading reading = new BodyReading(Ids.next(), kind, value, measuredOn, blankToNull(note));
        store.insertMetric(reading);
        return reading;
    }

    public Optional<BodyReading> latest(MetricKind kind) {
        return store.latestMetric(kind);
    }

    public List<BodyReading> recent(MetricKind kind, int limit) {
        return store.recentMetrics(kind, limit);
    }

    private void checkRange(MetricKind kind, long valueMilli) {
        BigDecimal value = Scaled.of(valueMilli);
        BigDecimal min;
        BigDecimal max;
        switch (kind) {
            case WEIGHT -> {
                min = BigDecimal.valueOf(20);
                max = BigDecimal.valueOf(300);
            }
            case WAIST -> {
                min = BigDecimal.valueOf(30);
                max = BigDecimal.valueOf(200);
            }
            default -> throw new IllegalStateException("没定义的指标：" + kind);
        }
        if (value.compareTo(min) < 0 || value.compareTo(max) > 0) {
            throw new RuleViolation(kind.getLabel() + " " + Scaled.display(valueMilli) + kind.getUnit()
                    + " 不像真的（合理范围 " + min.toPlainString() + "–" + max.toPlainString() + "）。是不是单位填错了？");
        }
    }

    // ---- 训练 ----

    @Transactional
    public Workout recordWorkout(WorkoutDraft draft) {
        LocalDate today = LocalDate.now(clock);
        if (draft.performedOn() == null) {
            throw new RuleViolation("训练日期必须填");
        }
        if (draft.performedOn().isAfter(today)) {
            throw new RuleViolation("还不能记未来的训练");
        }
        if (draft.mainLift() == null) {
            throw new RuleViolation("动作必须选一个");
        }
        if (draft.perSideMilli() < 0 || draft.perSideMilli() > 500_000L) {
            throw new RuleViolation("单边片重看着不对（0–500kg）");
        }
        if (draft.reps() != null && (draft.reps() < 1 || draft.reps() > 30)) {
            throw new RuleViolation("次数要在 1–30 之间");
        }
        if (draft.sets() != null && (draft.sets() < 1 || draft.sets() > MAX_SETS)) {
            throw new RuleViolation("组数要在 1–" + MAX_SETS + " 之间");
        }

        Workout workout = new Workout(Ids.next(), draft.performedOn(), draft.mainLift(),
                barbell.total(draft.perSideMilli()), draft.reps(), draft.sets(), blankToNull(draft.note()));
        store.insertWorkout(workout);
        return workout;
    }

    public List<Workout> recentWorkouts(int limit) {
        return store.recentWorkouts(limit);
    }

    public void deleteWorkout(String id) {
        store.softDeleteWorkout(id, Instant.now(clock));
    }

    // ---- 统计 ----

    /**
     * 最近 {@code weeks} 个自然周（周一起）的最高负荷，从旧到新。
     * 没有记录的周 topMilli 为 null，不参与 4 周判断。
     */
    public List<WeeklyTop> weeklyTops(Exercise exercise, int weeks) {
        LocalDate today = LocalDate.now(clock);
        LocalDate thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate firstMonday = thisMonday.minusWeeks(weeks - 1L);

        Map<LocalDate, Long> tops = store.workoutsSince(firstMonday).stream()
                .filter(workout -> workout.mainLift() == exercise)
                .filter(workout -> !workout.performedOn().isAfter(today))
                .collect(Collectors.toMap(
                        workout -> workout.performedOn().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
                        workout -> workout.totalMilli(),
                        Math::max));

        List<WeeklyTop> result = new ArrayList<>();
        for (int i = 0; i < weeks; i++) {
            LocalDate monday = firstMonday.plusWeeks(i);
            result.add(new WeeklyTop(monday, tops.get(monday)));
        }
        return result;
    }

    public boolean stalled(Exercise exercise) {
        return StallRule.flat(weeklyTops(exercise, StallRule.WEEKS));
    }

    /** 最近 {@code days} 天里有训练的天数（同一天练两个动作只算一次）。 */
    public int sessionsInLast(int days) {
        LocalDate today = LocalDate.now(clock);
        LocalDate from = today.minusDays(days - 1L);
        return (int) store.workoutsSince(from).stream()
                .map(Workout::performedOn)
                .filter(day -> !day.isBefore(from) && !day.isAfter(today))
                .distinct()
                .count();
    }

    public List<WeeklyTop> topsNewestFirst(Exercise exercise, int weeks) {
        List<WeeklyTop> tops = weeklyTops(exercise, weeks);
        List<WeeklyTop> reversed = new ArrayList<>(tops);
        reversed.sort(Comparator.comparing(WeeklyTop::weekStart).reversed());
        return reversed;
    }

    private LocalDate parseDate(String raw, LocalDate fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException e) {
            throw new RuleViolation("「" + raw.trim() + "」不是合法日期");
        }
    }

    private static String blankToNull(String raw) {
        return raw == null || raw.isBlank() ? null : raw.trim();
    }
}
