package com.actreflect.goal.adapter;

import com.actreflect.goal.domain.Goal;
import com.actreflect.shared.Scaled;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 页面只读这个对象，不直接读 Goal —— 单位、时区、缺什么的文案都在这层定。
 */
public class GoalView {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final String id;
    private final String title;
    private final String domainLabel;
    private final String roleLabel;
    private final String metricLabel;
    private final String baseline;
    private final String target;
    private final String startedOn;
    private final String dueOn;
    private final String statusLabel;
    private final String closedReason;
    private final List<String> missing;
    private final boolean active;
    private final boolean draft;

    private GoalView(String id, String title, String domainLabel, String roleLabel, String metricLabel,
                     String baseline, String target, String startedOn, String dueOn, String statusLabel,
                     String closedReason, List<String> missing, boolean active, boolean draft) {
        this.id = id;
        this.title = title;
        this.domainLabel = domainLabel;
        this.roleLabel = roleLabel;
        this.metricLabel = metricLabel;
        this.baseline = baseline;
        this.target = target;
        this.startedOn = startedOn;
        this.dueOn = dueOn;
        this.statusLabel = statusLabel;
        this.closedReason = closedReason;
        this.missing = missing;
        this.active = active;
        this.draft = draft;
    }

    public static GoalView of(Goal goal, ZoneId zone) {
        List<String> missing = new ArrayList<>();
        if (goal.isDraft()) {
            if (!goal.hasBaseline()) {
                missing.add("基线值（设为进行中必填）");
            }
            if (goal.targetMilli() == null) {
                missing.add("目标值（建议填）");
            }
        }
        String unit = goal.unit();
        return new GoalView(
                goal.id(),
                goal.title(),
                goal.domain().getLabel(),
                goal.role().getLabel(),
                goal.metricKey().getLabel(),
                goal.baselineMilli() == null ? "—" : amount(goal.baselineMilli(), unit),
                goal.targetMilli() == null ? "—" : amount(goal.targetMilli(), unit),
                goal.startedAt() == null ? null : goal.startedAt().atZone(zone).toLocalDate().format(DAY),
                goal.dueOn() == null ? null : goal.dueOn().format(DAY),
                goal.status().getLabel(),
                goal.closedReason(),
                List.copyOf(missing),
                goal.isActive(),
                goal.isDraft());
    }

    private static String amount(long milli, String unit) {
        String value = Scaled.display(milli);
        return "%".equals(unit) ? value + "%" : value + " " + unit;
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDomainLabel() {
        return domainLabel;
    }

    public String getRoleLabel() {
        return roleLabel;
    }

    public String getMetricLabel() {
        return metricLabel;
    }

    public String getBaseline() {
        return baseline;
    }

    public String getTarget() {
        return target;
    }

    public String getStartedOn() {
        return startedOn;
    }

    public String getDueOn() {
        return dueOn;
    }

    public String getStatusLabel() {
        return statusLabel;
    }

    public String getClosedReason() {
        return closedReason;
    }

    public List<String> getMissing() {
        return missing;
    }

    public boolean isActive() {
        return active;
    }

    public boolean isDraft() {
        return draft;
    }
}
