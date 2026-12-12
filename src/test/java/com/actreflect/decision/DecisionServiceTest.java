package com.actreflect.decision;

import com.actreflect.TestProps;
import com.actreflect.decision.app.DecisionService;
import com.actreflect.decision.app.NewDecision;
import com.actreflect.decision.app.NewReview;
import com.actreflect.decision.app.ReviewedDecision;
import com.actreflect.decision.domain.Decision;
import com.actreflect.decision.domain.Quadrant;
import com.actreflect.decision.domain.Side;
import com.actreflect.decision.domain.ThesisHeld;
import com.actreflect.decision.domain.ThesisTag;
import com.actreflect.shared.RuleViolation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class DecisionServiceTest {

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        TestProps.apply(registry);
    }

    @Autowired
    DecisionService decisions;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    Clock clock;

    private LocalDate today;

    @BeforeEach
    void setUp() {
        jdbc.sql("delete from decision_review").update();
        jdbc.sql("delete from decision").update();
        today = LocalDate.now(clock);
    }

    private String recordBuy() {
        return decisions.record(new NewDecision(
                "600000", "浦发银行", Side.BUY, 10_000L, 100_000L,
                "分红稳定，估值在低位", ThesisTag.FUNDAMENTAL));
    }

    // ---- 记录 ----

    @Test
    void a_decision_comes_back_as_recorded() {
        String id = recordBuy();

        Decision stored = decisions.find(id).orElseThrow();

        assertThat(stored.instrumentCode()).isEqualTo("600000");
        assertThat(stored.instrumentName()).isEqualTo("浦发银行");
        assertThat(stored.side()).isEqualTo(Side.BUY);
        assertThat(stored.entryPriceMilli()).isEqualTo(10_000L);
        assertThat(stored.quantityMilli()).isEqualTo(100_000L);
        assertThat(stored.reason()).isEqualTo("分红稳定，估值在低位");
        assertThat(stored.thesisTag()).isEqualTo(ThesisTag.FUNDAMENTAL);
    }

    @Test
    void quantity_may_be_left_out() {
        String id = decisions.record(new NewDecision(
                "000001", "平安银行", Side.SELL, 12_000L, null,
                "到了我认的价", ThesisTag.TECHNICAL));

        assertThat(decisions.find(id).orElseThrow().quantityMilli()).isNull();
    }

    @Test
    void a_bad_code_is_rejected() {
        assertThatThrownBy(() -> decisions.record(new NewDecision(
                "60000", "浦发银行", Side.BUY, 10_000L, null, "理由", ThesisTag.FUNDAMENTAL)))
                .isInstanceOf(RuleViolation.class)
                .hasMessageContaining("6 位");
    }

    @Test
    void a_blank_reason_is_rejected() {
        assertThatThrownBy(() -> decisions.record(new NewDecision(
                "600000", "浦发银行", Side.BUY, 10_000L, null, "   ", ThesisTag.FUNDAMENTAL)))
                .isInstanceOf(RuleViolation.class)
                .hasMessageContaining("为什么");
    }

    @Test
    void a_missing_thesis_tag_is_rejected() {
        assertThatThrownBy(() -> decisions.record(new NewDecision(
                "600000", "浦发银行", Side.BUY, 10_000L, null, "理由", null)))
                .isInstanceOf(RuleViolation.class);
    }

    // ---- 回看 ----

    @Test
    void a_review_shows_up_as_the_latest() {
        String id = recordBuy();

        decisions.review(id, new NewReview(11_000L, ThesisHeld.YES, "还在", today));

        ReviewedDecision reviewed = decisions.latest(10).get(0);
        assertThat(reviewed.reviewed()).isTrue();
        assertThat(reviewed.latestReview().currentPriceMilli()).isEqualTo(11_000L);
        assertThat(reviewed.reviewCount()).isEqualTo(1);
        assertThat(reviewed.quadrant()).isEqualTo(Quadrant.RIGHT);
    }

    @Test
    void the_second_review_wins_but_both_are_kept() {
        String id = recordBuy();
        decisions.review(id, new NewReview(11_000L, ThesisHeld.YES, "第一次", today));
        decisions.review(id, new NewReview(9_000L, ThesisHeld.NO, "第二次", today));

        ReviewedDecision reviewed = decisions.latest(10).get(0);
        assertThat(reviewed.reviewCount()).isEqualTo(2);
        assertThat(reviewed.latestReview().note()).isEqualTo("第二次");
        assertThat(reviewed.quadrant()).isEqualTo(Quadrant.WRONG);
        assertThat(decisions.reviewsOf(id)).hasSize(2);
    }

    @Test
    void a_future_review_date_is_rejected() {
        String id = recordBuy();

        assertThatThrownBy(() -> decisions.review(id, new NewReview(
                11_000L, ThesisHeld.YES, null, today.plusDays(1))))
                .isInstanceOf(RuleViolation.class)
                .hasMessageContaining("未来");
    }

    @Test
    void a_review_date_before_the_record_is_rejected() {
        String id = recordBuy();

        assertThatThrownBy(() -> decisions.review(id, new NewReview(
                11_000L, ThesisHeld.YES, null, today.minusDays(1))))
                .isInstanceOf(RuleViolation.class)
                .hasMessageContaining("不能早于");
    }

    @Test
    void reviewing_something_that_does_not_exist_is_rejected() {
        assertThatThrownBy(() -> decisions.review("nope", new NewReview(
                11_000L, ThesisHeld.YES, null, today)))
                .isInstanceOf(RuleViolation.class);
    }

    // ---- 象限统计 ----

    @Test
    void only_reviewed_decisions_enter_the_counts() {
        String a = recordBuy();
        recordBuy();
        decisions.review(a, new NewReview(11_000L, ThesisHeld.YES, null, today));

        Map<Quadrant, Integer> counts = decisions.quadrantCounts();

        assertThat(counts).containsKeys(Quadrant.values());
        assertThat(counts.get(Quadrant.RIGHT)).isEqualTo(1);
        assertThat(counts.values().stream().mapToInt(Integer::intValue).sum()).isEqualTo(1);
    }

    @Test
    void most_recent_first() {
        String older = decisions.record(new NewDecision(
                "600000", "浦发银行", Side.BUY, 10_000L, null, "第一条", ThesisTag.GUT));
        decisions.record(new NewDecision(
                "000001", "平安银行", Side.SELL, 12_000L, null, "第二条", ThesisTag.GUT));

        List<ReviewedDecision> cards = decisions.latest(10);

        assertThat(cards).hasSize(2);
        assertThat(cards.get(0).decision().id()).isNotEqualTo(older);
    }
}
