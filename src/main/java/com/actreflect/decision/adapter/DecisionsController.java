package com.actreflect.decision.adapter;

import com.actreflect.decision.app.DecisionService;
import com.actreflect.decision.app.NewDecision;
import com.actreflect.decision.app.NewReview;
import com.actreflect.decision.app.ReviewedDecision;
import com.actreflect.decision.domain.Decision;
import com.actreflect.decision.domain.DecisionReview;
import com.actreflect.decision.domain.Quadrant;
import com.actreflect.decision.domain.Side;
import com.actreflect.decision.domain.ThesisHeld;
import com.actreflect.decision.domain.ThesisTag;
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
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/decisions")
public class DecisionsController {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MM-dd");
    private static final int SHOW = 100;

    private final DecisionService decisions;

    public DecisionsController(DecisionService decisions) {
        this.decisions = decisions;
    }

    @GetMapping
    public String page(Model model) {
        model.addAttribute("cur", "decisions");
        model.addAttribute("page", build());
        model.addAttribute("sides", Side.values());
        model.addAttribute("tags", ThesisTag.values());
        model.addAttribute("helds", ThesisHeld.values());
        model.addAttribute("today", LocalDate.now());
        return "decisions";
    }

    @PostMapping
    public String add(@RequestParam(value = "code", required = false) String code,
                      @RequestParam(value = "name", required = false) String name,
                      @RequestParam(value = "side", required = false) String side,
                      @RequestParam(value = "entry", required = false) String entry,
                      @RequestParam(value = "quantity", required = false) String quantity,
                      @RequestParam(value = "reason", required = false) String reason,
                      @RequestParam(value = "thesisTag", required = false) String thesisTag,
                      RedirectAttributes flash) {
        try {
            decisions.record(new NewDecision(
                    code,
                    name,
                    Side.valueOf(side),
                    Scaled.parseRequired(entry, "入场价"),
                    Scaled.parse(quantity),
                    reason,
                    ThesisTag.valueOf(thesisTag)));
            flash.addFlashAttribute("ok", "记下了一条。想改主意就再记一条——已有的那条不会被改。");
        } catch (RuleViolation | IllegalArgumentException e) {
            flash.addFlashAttribute("err", e.getMessage());
        }
        return "redirect:/decisions";
    }

    @PostMapping("/{id}/reviews")
    public String review(@PathVariable String id,
                         @RequestParam(value = "current", required = false) String current,
                         @RequestParam(value = "thesisHeld", required = false) String thesisHeld,
                         @RequestParam(value = "note", required = false) String note,
                         @RequestParam(value = "reviewedOn", required = false) String reviewedOn,
                         RedirectAttributes flash) {
        try {
            LocalDate on = reviewedOn == null || reviewedOn.isBlank()
                    ? LocalDate.now()
                    : LocalDate.parse(reviewedOn.trim());
            decisions.review(id, new NewReview(
                    Scaled.parseRequired(current, "当前价"),
                    ThesisHeld.valueOf(thesisHeld),
                    note,
                    on));
            flash.addFlashAttribute("ok", "回看记下了。");
        } catch (RuleViolation | IllegalArgumentException e) {
            flash.addFlashAttribute("err", e.getMessage());
        } catch (java.time.format.DateTimeParseException e) {
            flash.addFlashAttribute("err", "日期格式不对");
        }
        return "redirect:/decisions";
    }

    private DecisionPage build() {
        List<DecisionPage.Card> cards = decisions.latest(SHOW).stream().map(this::toCard).toList();
        Map<Quadrant, Integer> counts = decisions.quadrantCounts();
        List<DecisionPage.Stat> stats = Arrays.stream(Quadrant.values())
                .map(quadrant -> new DecisionPage.Stat(
                        quadrant.getLabel(),
                        quadrant.getGloss(),
                        counts.getOrDefault(quadrant, 0)))
                .toList();
        return new DecisionPage(cards, stats);
    }

    private DecisionPage.Card toCard(ReviewedDecision reviewed) {
        Decision decision = reviewed.decision();
        DecisionReview latest = reviewed.latestReview();
        Quadrant quadrant = reviewed.quadrant();

        String reviewLine = null;
        String note = null;
        if (latest != null) {
            reviewLine = latest.reviewedOn().format(DAY)
                    + " 回看 · " + latest.thesisHeld().getLabel()
                    + " · 当前 " + Scaled.display(latest.currentPriceMilli());
            note = latest.note();
        }

        return new DecisionPage.Card(
                decision.id(),
                decision.instrumentCode(),
                decision.instrumentName(),
                decision.side().getLabel(),
                Scaled.display(decision.entryPriceMilli()),
                decision.quantityMilli() == null ? null : Scaled.display(decision.quantityMilli()),
                decision.reason(),
                decision.thesisTag().getLabel(),
                LocalDate.ofInstant(decision.createdAt(), ZoneId.systemDefault()).format(DAY),
                reviewed.reviewed(),
                quadrant == null ? null : quadrant.getLabel(),
                quadrant == null ? null : quadrant.getGloss(),
                reviewLine,
                note,
                reviewed.reviewCount());
    }
}
