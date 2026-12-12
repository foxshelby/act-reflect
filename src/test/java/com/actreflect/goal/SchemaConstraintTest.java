package com.actreflect.goal;

import com.actreflect.TestProps;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.sql.Types;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 规则写在数据库里，不只写在 service 里。
 * 这几条测试绕过 GoalService 直接插数据，证明数据库自己会拒绝。
 */
@SpringBootTest
class SchemaConstraintTest {

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        TestProps.apply(registry);
    }

    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void clean() {
        jdbc.sql("delete from goal").update();
    }

    @Test
    void two_active_primaries_are_refused_by_the_index() {
        insert("g1", "ACTIVE", "PRIMARY", 80_000L);

        assertThatThrownBy(() -> insert("g2", "ACTIVE", "PRIMARY", 90_000L))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void one_active_primary_and_one_active_supporting_fit() {
        insert("g1", "ACTIVE", "PRIMARY", 80_000L);

        assertThatCode(() -> insert("g2", "ACTIVE", "SUPPORTING", 12_000L)).doesNotThrowAnyException();
    }

    @Test
    void active_without_baseline_is_refused_by_the_check() {
        assertThatThrownBy(() -> insert("g3", "ACTIVE", "PRIMARY", null))
                .isInstanceOf(DataAccessException.class);
    }

    @Test
    void soft_deleted_active_goal_frees_the_slot() {
        insert("g1", "ACTIVE", "PRIMARY", 80_000L);
        jdbc.sql("update goal set deleted_at = '2026-01-02T00:00:00Z' where id = 'g1'").update();

        assertThatCode(() -> insert("g2", "ACTIVE", "PRIMARY", 90_000L)).doesNotThrowAnyException();
    }

    private void insert(String id, String status, String role, Long baselineMilli) {
        jdbc.sql("""
                        insert into goal (id, domain, role, title, metric_key, unit, baseline_milli, target_milli,
                                          started_at, due_on, status, closed_reason, created_at, deleted_at)
                        values (:id, 'BODY', :role, '压测行', 'BODY_WAIST', 'cm', :baseline, 85000,
                                null, null, :status, null, '2026-01-01T00:00:00Z', null)
                        """)
                .param("id", id, Types.VARCHAR)
                .param("role", role, Types.VARCHAR)
                .param("baseline", baselineMilli, Types.INTEGER)
                .param("status", status, Types.VARCHAR)
                .update();
    }
}
