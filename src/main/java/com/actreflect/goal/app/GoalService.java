package com.actreflect.goal.app;

import com.actreflect.goal.domain.Goal;
import com.actreflect.shared.Ids;
import com.actreflect.shared.Now;
import com.actreflect.shared.RuleViolation;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * 目标的全部规则都在这里。仓储只提供「插入」和几个收窄的 UPDATE，
 * 没有通用 update，所以标题/基线这类用户原始值不会被悄悄改掉。
 */
@Service
public class GoalService {

    private final GoalStore goals;
    private final Clock clock;

    public GoalService(GoalStore goals, Clock clock) {
        this.goals = goals;
        this.clock = clock;
    }

    public List<Goal> liveGoals() {
        return goals.findLive();
    }

    public List<Goal> closedGoals() {
        return goals.findClosed();
    }

    public Goal create(NewGoal cmd) {
        String title = cmd.title() == null ? "" : cmd.title().trim();
        if (title.isEmpty()) {
            throw new RuleViolation("标题不能为空");
        }
        if (title.length() > 60) {
            throw new RuleViolation("标题太长了，一句话说清要推到哪");
        }
        if (cmd.metricKey().getDomain() != cmd.domain()) {
            throw new RuleViolation("指标「" + cmd.metricKey().getLabel() + "」属于"
                    + cmd.metricKey().getDomain().getLabel() + "，和这个目标不是一类");
        }
        Goal occupying = goals.findLiveByRole(cmd.role());
        if (occupying != null) {
            throw new RuleViolation("已经有" + cmd.role().getLabel() + "目标了：" + occupying.title() + "。先关掉它");
        }
        if (cmd.baselineMilli() != null && cmd.baselineMilli().equals(cmd.targetMilli())) {
            throw new RuleViolation("目标值和基线值一样，等于没有目标");
        }
        if (cmd.dueOn() != null && cmd.dueOn().isBefore(LocalDate.now(clock))) {
            throw new RuleViolation("截止日期已经在过去了");
        }

        Goal goal = Goal.draft(Ids.next(), cmd.domain(), cmd.role(), title, cmd.metricKey(),
                cmd.baselineMilli(), cmd.targetMilli(), cmd.dueOn(), Now.instant(clock));
        goals.insert(goal);
        return goal;
    }

    public void activate(String id) {
        Goal goal = require(id);
        if (goal.isActive()) {
            throw new RuleViolation("它已经在进行中了");
        }
        if (goal.isClosed()) {
            throw new RuleViolation("已关闭的目标不能重新打开，直接新建一个");
        }
        if (!goal.hasBaseline()) {
            throw new RuleViolation("还缺基线值。没有起点，就没法说「推进了多少」");
        }
        Goal other = goals.findActiveByRole(goal.role());
        if (other != null) {
            throw new RuleViolation("「" + other.title() + "」已经是" + goal.role().getLabel() + "了，先关掉它");
        }
        if (goals.activate(id, Now.instant(clock)) == 0) {
            throw new RuleViolation("状态已经变了，刷新再看看");
        }
    }

    public void close(String id, String reason) {
        Goal goal = require(id);
        if (goal.isClosed()) {
            throw new RuleViolation("它已经关闭了");
        }
        String text = reason == null ? "" : reason.trim();
        if (text.length() < 4) {
            throw new RuleViolation("关闭要写原因：为什么这件事不再值得推了");
        }
        if (goals.close(id, text) == 0) {
            throw new RuleViolation("状态已经变了，刷新再看看");
        }
    }

    public void delete(String id) {
        Goal goal = require(id);
        if (goal.isActive()) {
            throw new RuleViolation("进行中的目标不能删，先关闭再删");
        }
        if (goals.softDelete(id, Now.instant(clock)) == 0) {
            throw new RuleViolation("删除失败，刷新再看看");
        }
    }

    private Goal require(String id) {
        return goals.findById(id).orElseThrow(() -> new RuleViolation("找不到这个目标"));
    }
}
