package com.actreflect.body.adapter;

import com.actreflect.body.app.BodyService;
import com.actreflect.body.app.WorkoutDraft;
import com.actreflect.body.domain.BodyReading;
import com.actreflect.body.domain.Exercise;
import com.actreflect.body.domain.MetricKind;
import com.actreflect.body.domain.StallRule;
import com.actreflect.body.domain.WeeklyTop;
import com.actreflect.body.domain.Workout;
import com.actreflect.shared.RuleViolation;
import com.actreflect.shared.Scaled;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

@Controller
@RequestMapping("/body")
public class BodyController {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MM-dd");
    private static final int RECENT = 6;

    private final BodyService body;

    public BodyController(BodyService body) {
        this.body = body;
    }

    @GetMapping
    public String page(Model model) {
        model.addAttribute("cur", "body");
        model.addAttribute("page", build());
        model.addAttribute("today", LocalDate.now());
        model.addAttribute("exercises", Exercise.values());
        return "body";
    }

    @PostMapping("/metrics")
    public String addMetric(@RequestParam("kind") String kind,
                            @RequestParam(value = "value", required = false) String value,
                            @RequestParam(value = "measuredOn", required = false) String measuredOn,
                            @RequestParam(value = "note", required = false) String note,
                            RedirectAttributes flash) {
        try {
            MetricKind metricKind = MetricKind.valueOf(kind);
            BodyReading reading = body.recordMetric(metricKind, value, measuredOn, note);
            flash.addFlashAttribute("ok", "记下了：" + metricKind.getLabel() + " "
                    + Scaled.display(reading.valueMilli()) + metricKind.getUnit());
        } catch (RuleViolation | IllegalArgumentException e) {
            flash.addFlashAttribute("err", e.getMessage());
        }
        return "redirect:/body";
    }

    @PostMapping("/workouts")
    public String addWorkout(@RequestParam(value = "performedOn", required = false) String performedOn,
                             @RequestParam(value = "mainLift", required = false) String mainLift,
                             @RequestParam(value = "perSide", required = false) String perSide,
                             @RequestParam(value = "reps", required = false) String reps,
                             @RequestParam(value = "sets", required = false) String sets,
                             @RequestParam(value = "note", required = false) String note,
                             RedirectAttributes flash) {
        try {
            LocalDate on = performedOn == null || performedOn.isBlank()
                    ? LocalDate.now()
                    : LocalDate.parse(performedOn.trim());
            Long load = Scaled.parse(perSide);
            if (load == null) {
                load = 0L;
            }
            WorkoutDraft draft = new WorkoutDraft(
                    on,
                    Exercise.valueOf(mainLift),
                    load,
                    parseCount(reps, "次数", 30),
                    parseCount(sets, "组数", 12),
                    note);
            Workout workout = body.recordWorkout(draft);
            flash.addFlashAttribute("ok", "记下了：" + workout.mainLift().getLabel()
                    + " 总重 " + Scaled.display(workout.totalMilli()) + "kg（单边 "
                    + Scaled.display(load) + "kg + 杠铃）");
        } catch (RuleViolation | IllegalArgumentException e) {
            flash.addFlashAttribute("err", e.getMessage());
        } catch (java.time.format.DateTimeParseException e) {
            flash.addFlashAttribute("err", "日期格式不对");
        }
        return "redirect:/body";
    }

    @PostMapping("/workouts/{id}/delete")
    public String deleteWorkout(@PathVariable String id, RedirectAttributes flash) {
        body.deleteWorkout(id);
        flash.addFlashAttribute("ok", "那条训练已删除（表里还留着，页面上看不见了）");
        return "redirect:/body";
    }

    // ---- 组装页面 ----

    private BodyPage build() {
        List<WeeklyTop> weeks = body.topsNewestFirst(Exercise.SQUAT, StallRule.WEEKS);

        return new BodyPage(
                metricCard(MetricKind.WEIGHT),
                metricCard(MetricKind.WAIST),
                body.recentWorkouts(RECENT).stream().map(this::toRow).toList(),
                weeks.stream().map(week -> new BodyPage.WeekRow(
                        week.weekStart().format(DAY),
                        week.hasData() ? Scaled.display(week.topMilli()) : "—",
                        week.hasData())).toList(),
                body.stalled(Exercise.SQUAT),
                body.sessionsInLast(28));
    }

    private BodyPage.MetricCard metricCard(MetricKind kind) {
        List<BodyReading> readings = body.recent(kind, RECENT);
        Optional<BodyReading> latest = readings.stream().findFirst();
        return new BodyPage.MetricCard(
                kind.getLabel(),
                kind.getUnit(),
                latest.map(reading -> Scaled.display(reading.valueMilli())).orElse("—"),
                latest.map(reading -> reading.measuredOn().format(DAY)).orElse(""),
                latest.isPresent(),
                readings.stream().map(reading -> new BodyPage.ReadingRow(
                        Scaled.display(reading.valueMilli()), reading.measuredOn().format(DAY))).toList());
    }

    private BodyPage.WorkoutRow toRow(Workout workout) {
        StringBuilder detail = new StringBuilder(Scaled.display(workout.totalMilli())).append("kg 总重");
        if (workout.reps() != null) {
            detail.append(" × ").append(workout.reps()).append(" 次");
        }
        if (workout.sets() != null) {
            detail.append(" × ").append(workout.sets()).append(" 组");
        }
        return new BodyPage.WorkoutRow(
                workout.id(),
                workout.performedOn().format(DAY),
                workout.mainLift().getLabel(),
                detail.toString(),
                Scaled.display(workout.totalMilli()));
    }

    /** 次数、组数可以不填；填了就必须是整数，范围交给 service 校验。 */
    private static Integer parseCount(String raw, String label, int max) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            throw new RuleViolation(label + "不是整数");
        }
    }
}
