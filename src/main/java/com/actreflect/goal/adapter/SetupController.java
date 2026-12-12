package com.actreflect.goal.adapter;

import com.actreflect.goal.app.GoalService;
import com.actreflect.goal.app.NewGoal;
import com.actreflect.goal.domain.Domain;
import com.actreflect.goal.domain.GoalRole;
import com.actreflect.goal.domain.MetricKey;
import com.actreflect.shared.AppProperties;
import com.actreflect.shared.RuleViolation;
import com.actreflect.shared.Scaled;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;

@Controller
public class SetupController {

    private final GoalService goals;
    private final AppProperties props;

    public SetupController(GoalService goals, AppProperties props) {
        this.goals = goals;
        this.props = props;
    }

    @GetMapping("/")
    public String root() {
        return "redirect:/setup";
    }

    @GetMapping("/setup")
    public String setup(Model model) {
        ZoneId zone = props.zoneId();
        model.addAttribute("live", goals.liveGoals().stream().map(g -> GoalView.of(g, zone)).toList());
        model.addAttribute("closed", goals.closedGoals().stream().map(g -> GoalView.of(g, zone)).toList());
        model.addAttribute("domains", Domain.values());
        model.addAttribute("roles", GoalRole.values());
        model.addAttribute("metrics", MetricKey.values());
        return "setup";
    }

    @PostMapping("/setup/goals")
    public String create(@RequestParam String domain,
                         @RequestParam String role,
                         @RequestParam(required = false) String title,
                         @RequestParam String metricKey,
                         @RequestParam(required = false) String baseline,
                         @RequestParam(required = false) String target,
                         @RequestParam(required = false) String dueOn,
                         RedirectAttributes redirect) {
        try {
            goals.create(new NewGoal(
                    Domain.valueOf(domain),
                    GoalRole.valueOf(role),
                    title,
                    MetricKey.of(metricKey),
                    Scaled.parse(baseline),
                    Scaled.parse(target),
                    date(dueOn)));
        } catch (RuleViolation | IllegalArgumentException e) {
            redirect.addFlashAttribute("err", e.getMessage());
        }
        return "redirect:/setup";
    }

    @PostMapping("/setup/goals/{id}/activate")
    public String activate(@PathVariable String id, RedirectAttributes redirect) {
        try {
            goals.activate(id);
        } catch (RuleViolation e) {
            redirect.addFlashAttribute("err", e.getMessage());
        }
        return "redirect:/setup";
    }

    @PostMapping("/setup/goals/{id}/close")
    public String close(@PathVariable String id,
                        @RequestParam(required = false) String reason,
                        RedirectAttributes redirect) {
        try {
            goals.close(id, reason);
        } catch (RuleViolation e) {
            redirect.addFlashAttribute("err", e.getMessage());
        }
        return "redirect:/setup";
    }

    @PostMapping("/setup/goals/{id}/delete")
    public String delete(@PathVariable String id, RedirectAttributes redirect) {
        try {
            goals.delete(id);
        } catch (RuleViolation e) {
            redirect.addFlashAttribute("err", e.getMessage());
        }
        return "redirect:/setup";
    }

    private static LocalDate date(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException e) {
            throw new RuleViolation("日期格式不对，应该是 2026-03-31 这样");
        }
    }
}
