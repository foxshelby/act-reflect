package com.actreflect.decision.app;

import com.actreflect.decision.domain.Decision;
import com.actreflect.decision.domain.DecisionReview;
import com.actreflect.decision.domain.Quadrant;
import com.actreflect.shared.Ids;
import com.actreflect.shared.Now;
import com.actreflect.shared.RuleViolation;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 记录与回看。这里没有「改」——决策的原话一旦落库，
 * 唯一的修正方式是再记一条新的。
 */
@Service
public class DecisionService {

    private static final Pattern CODE = Pattern.compile("\\d{6}");
    private static final int NAME_MAX = 20;
    private static final int REASON_MAX = 500;
    private static final int NOTE_MAX = 300;
    private static final int COUNT_LIMIT = 1000;

    private final DecisionStore store;
    private final Clock clock;

    public DecisionService(DecisionStore store, Clock clock) {
        this.store = store;
        this.clock = clock;
    }

    public String record(NewDecision input) {
        String code = trimmed(input.instrumentCode());
        if (code == null || !CODE.matcher(code).matches()) {
            throw new RuleViolation("股票代码是 6 位数字");
        }
        String name = trimmed(input.instrumentName());
        if (name == null) {
            throw new RuleViolation("写一下标的名称");
        }
        if (name.length() > NAME_MAX) {
            throw new RuleViolation("名称最多 " + NAME_MAX + " 个字");
        }
        if (input.side() == null) {
            throw new RuleViolation("选一下买还是卖");
        }
        if (input.entryPriceMilli() == null || input.entryPriceMilli() <= 0) {
            throw new RuleViolation("入场价要大于 0");
        }
        if (input.quantityMilli() != null && input.quantityMilli() <= 0) {
            throw new RuleViolation("数量要大于 0，不记就留空");
        }
        String reason = trimmed(input.reason());
        if (reason == null) {
            throw new RuleViolation("写一句为什么买/卖——这条事后补不了");
        }
        if (reason.length() > REASON_MAX) {
            throw new RuleViolation("理由最多 " + REASON_MAX + " 字");
        }
        if (input.thesisTag() == null) {
            throw new RuleViolation("选一个理由类型");
        }

        Decision decision = new Decision(
                Ids.next(),
                code,
                name,
                input.side(),
                input.entryPriceMilli(),
                input.quantityMilli(),
                reason,
                input.thesisTag(),
                Now.instant(clock));
        store.insert(decision);
        return decision.id();
    }

    public void review(String decisionId, NewReview input) {
        Decision decision = store.findById(decisionId)
                .orElseThrow(() -> new RuleViolation("这条决策不存在"));
        if (input.currentPriceMilli() == null || input.currentPriceMilli() <= 0) {
            throw new RuleViolation("当前价要大于 0");
        }
        if (input.thesisHeld() == null) {
            throw new RuleViolation("当初的理由还成立吗——选一个");
        }

        LocalDate today = LocalDate.now(clock);
        LocalDate on = input.reviewedOn() == null ? today : input.reviewedOn();
        LocalDate recorded = LocalDate.ofInstant(decision.createdAt(), clock.getZone());
        if (on.isAfter(today)) {
            throw new RuleViolation("回看日期不能是未来");
        }
        if (on.isBefore(recorded)) {
            throw new RuleViolation("回看日期不能早于记录那天（" + recorded + "）");
        }

        String note = trimmed(input.note());
        if (note != null && note.length() > NOTE_MAX) {
            throw new RuleViolation("备注最多 " + NOTE_MAX + " 字");
        }

        store.insertReview(new DecisionReview(
                Ids.next(),
                decisionId,
                input.currentPriceMilli(),
                input.thesisHeld(),
                note,
                on,
                Now.instant(clock)));
    }

    /** 最近记录 + 各自最近一次回看。没回看过的卡片 reviewed() 为 false。 */
    public List<ReviewedDecision> latest(int limit) {
        Map<String, DecisionReview> newest = new HashMap<>();
        Map<String, Integer> counts = new HashMap<>();
        for (DecisionReview review : store.allReviews()) {
            counts.merge(review.decisionId(), 1, Integer::sum);
            newest.putIfAbsent(review.decisionId(), review);
        }
        return store.recent(limit).stream()
                .map(decision -> new ReviewedDecision(
                        decision,
                        newest.get(decision.id()),
                        counts.getOrDefault(decision.id(), 0)))
                .toList();
    }

    /** 四格计数，四格永远都在（0 也显示）。 */
    public Map<Quadrant, Integer> quadrantCounts() {
        Map<Quadrant, Integer> counts = new EnumMap<>(Quadrant.class);
        for (Quadrant quadrant : Quadrant.values()) {
            counts.put(quadrant, 0);
        }
        for (ReviewedDecision reviewed : latest(COUNT_LIMIT)) {
            Quadrant quadrant = reviewed.quadrant();
            if (quadrant != null) {
                counts.merge(quadrant, 1, Integer::sum);
            }
        }
        return counts;
    }

    public List<DecisionReview> reviewsOf(String decisionId) {
        return store.reviewsOf(decisionId);
    }

    public Optional<Decision> find(String id) {
        return store.findById(id);
    }

    private static String trimmed(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        return value.isEmpty() ? null : value;
    }
}
