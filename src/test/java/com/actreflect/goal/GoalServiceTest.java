package com.actreflect.goal;

import com.actreflect.TestProps;
import com.actreflect.goal.app.GoalService;
import com.actreflect.goal.app.NewGoal;
import com.actreflect.goal.domain.Domain;
import com.actreflect.goal.domain.Goal;
import com.actreflect.goal.domain.GoalRole;
import com.actreflect.goal.domain.MetricKey;
import com.actreflect.shared.RuleViolation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class GoalServiceTest {

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        TestProps.apply(registry);
    }

    @Autowired
    GoalService goals;

    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void clean() {
        jdbc.sql("delete from goal").update();
    }

    private Goal create(Domain domain, GoalRole role, String title, MetricKey key, Long baseline, Long target) {
        return goals.create(new NewGoal(domain, role, title, key, baseline, target, null));
    }

    @Test
    void without_baseline_a_goal_is_only_a_draft() {
        Goal goal = create(Domain.BODY, GoalRole.PRIMARY, "深蹲推到 100kg", MetricKey.BODY_SQUAT_LOAD, null, 100_000L);

        assertThat(goal.isDraft()).isTrue();
        assertThat(goal.baselineMilli()).isNull();
    }

    @Test
    void cannot_activate_a_goal_without_a_baseline() {
        Goal goal = create(Domain.BODY, GoalRole.PRIMARY, "深蹲推到 100kg", MetricKey.BODY_SQUAT_LOAD, null, 100_000L);

        assertThatThrownBy(() -> goals.activate(goal.id()))
                .isInstanceOf(RuleViolation.class)
                .hasMessageContaining("基线值");
    }

    @Test
    void activating_stamps_the_start_time() {
        Goal goal = create(Domain.BODY, GoalRole.PRIMARY, "深蹲推到 100kg", MetricKey.BODY_SQUAT_LOAD, 80_000L, 100_000L);

        goals.activate(goal.id());

        Goal reloaded = goals.liveGoals().iterator().next();
        assertThat(reloaded.id()).isEqualTo(goal.id());
        assertThat(reloaded.isActive()).isTrue();
        assertThat(reloaded.startedAt()).isNotNull();
    }

    @Test
    void only_one_primary_at_a_time() {
        Goal first = create(Domain.BODY, GoalRole.PRIMARY, "深蹲推到 100kg", MetricKey.BODY_SQUAT_LOAD, 80_000L, 100_000L);
        goals.activate(first.id());

        assertThatThrownBy(() -> create(Domain.FINANCE, GoalRole.PRIMARY, "命中率到 55%", MetricKey.FINANCE_HIT_RATE, 12_000L, 55_000L))
                .isInstanceOf(RuleViolation.class)
                .hasMessageContaining("主攻");
    }

    @Test
    void supporting_slot_is_independent_from_primary() {
        Goal primary = create(Domain.BODY, GoalRole.PRIMARY, "深蹲推到 100kg", MetricKey.BODY_SQUAT_LOAD, 80_000L, 100_000L);
        goals.activate(primary.id());

        Goal supporting = create(Domain.FINANCE, GoalRole.SUPPORTING, "命中率到 55%", MetricKey.FINANCE_HIT_RATE, 12_000L, 55_000L);
        goals.activate(supporting.id());

        assertThat(goals.liveGoals()).hasSize(2);
        assertThat(goals.liveGoals()).allMatch(Goal::isActive);
    }

    @Test
    void a_metric_from_another_domain_is_refused() {
        assertThatThrownBy(() -> create(Domain.BODY, GoalRole.PRIMARY, "腰围", MetricKey.FINANCE_HIT_RATE, 90_000L, 85_000L))
                .isInstanceOf(RuleViolation.class)
                .hasMessageContaining("不是一类");
    }

    @Test
    void an_active_goal_cannot_be_deleted() {
        Goal goal = create(Domain.BODY, GoalRole.PRIMARY, "深蹲推到 100kg", MetricKey.BODY_SQUAT_LOAD, 80_000L, 100_000L);
        goals.activate(goal.id());

        assertThatThrownBy(() -> goals.delete(goal.id()))
                .isInstanceOf(RuleViolation.class)
                .hasMessageContaining("先关闭");
    }

    @Test
    void closing_requires_a_real_reason() {
        Goal goal = create(Domain.BODY, GoalRole.PRIMARY, "深蹲推到 100kg", MetricKey.BODY_SQUAT_LOAD, 80_000L, 100_000L);

        assertThatThrownBy(() -> goals.close(goal.id(), "算了"))
                .isInstanceOf(RuleViolation.class)
                .hasMessageContaining("原因");
    }

    @Test
    void closing_frees_the_slot_and_keeps_the_reason() {
        Goal goal = create(Domain.BODY, GoalRole.PRIMARY, "深蹲推到 100kg", MetricKey.BODY_SQUAT_LOAD, 80_000L, 100_000L);
        goals.activate(goal.id());

        goals.close(goal.id(), "膝盖伤，改骑车间歇");

        assertThat(goals.closedGoals()).hasSize(1);
        assertThat(goals.closedGoals().iterator().next().closedReason()).isEqualTo("膝盖伤，改骑车间歇");

        Goal next = create(Domain.FINANCE, GoalRole.PRIMARY, "命中率到 55%", MetricKey.FINANCE_HIT_RATE, 12_000L, 55_000L);
        assertThat(next.isDraft()).isTrue();
    }

    @Test
    void a_closed_goal_cannot_be_reopened() {
        Goal goal = create(Domain.BODY, GoalRole.PRIMARY, "深蹲推到 100kg", MetricKey.BODY_SQUAT_LOAD, 80_000L, 100_000L);
        goals.close(goal.id(), "换方向了，暂时不推这个");

        assertThatThrownBy(() -> goals.activate(goal.id()))
                .isInstanceOf(RuleViolation.class)
                .hasMessageContaining("不能重新打开");
    }

    @Test
    void deleting_a_draft_removes_it_from_view_but_not_from_table() {
        Goal goal = create(Domain.BODY, GoalRole.PRIMARY, "深蹲推到 100kg", MetricKey.BODY_SQUAT_LOAD, null, 100_000L);

        goals.delete(goal.id());

        assertThat(goals.liveGoals()).isEmpty();
        Integer rows = jdbc.sql("select count(*) from goal where id = :id")
                .param("id", goal.id())
                .query(Integer.class)
                .single();
        assertThat(rows).isEqualTo(1);
    }
}
