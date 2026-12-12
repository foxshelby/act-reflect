package com.actreflect.goal.adapter;

import com.actreflect.goal.app.GoalStore;
import com.actreflect.goal.domain.Domain;
import com.actreflect.goal.domain.Goal;
import com.actreflect.goal.domain.GoalRole;
import com.actreflect.goal.domain.GoalStatus;
import com.actreflect.goal.domain.MetricKey;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * 只有「读」「插入」「收窄的三个 UPDATE」。没有通用 update ——
 * 标题、基线值、指标这些用户原始输入，落库之后没有任何代码路径能改。
 */
@Repository
public class GoalRepository implements GoalStore {

    private static final String COLS = """
            id, domain, role, title, metric_key, unit, baseline_milli, target_milli,
            started_at, due_on, status, closed_reason, created_at, deleted_at""";

    private final JdbcClient jdbc;
    private final RowMapper<Goal> mapper = this::map;

    public GoalRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Goal> findLive() {
        return jdbc.sql("select " + COLS + " from goal"
                        + " where deleted_at is null and status <> 'CLOSED'"
                        + " order by case status when 'ACTIVE' then 0 else 1 end, created_at")
                .query(mapper)
                .list();
    }

    public List<Goal> findClosed() {
        return jdbc.sql("select " + COLS + " from goal"
                        + " where deleted_at is null and status = 'CLOSED'"
                        + " order by created_at desc")
                .query(mapper)
                .list();
    }

    public Optional<Goal> findById(String id) {
        return jdbc.sql("select " + COLS + " from goal where id = :id and deleted_at is null")
                .param("id", id, Types.VARCHAR)
                .query(mapper)
                .optional();
    }

    /** 同角色下还没关闭的那个（草稿或进行中）。用来守住「1 主攻 + 1 副攻」。 */
    public Goal findLiveByRole(GoalRole role) {
        return jdbc.sql("select " + COLS + " from goal"
                        + " where role = :role and deleted_at is null and status <> 'CLOSED'"
                        + " order by created_at limit 1")
                .param("role", role.name(), Types.VARCHAR)
                .query(mapper)
                .optional()
                .orElse(null);
    }

    public Goal findActiveByRole(GoalRole role) {
        return jdbc.sql("select " + COLS + " from goal"
                        + " where role = :role and deleted_at is null and status = 'ACTIVE' limit 1")
                .param("role", role.name(), Types.VARCHAR)
                .query(mapper)
                .optional()
                .orElse(null);
    }

    public void insert(Goal goal) {
        jdbc.sql("""
                        insert into goal (id, domain, role, title, metric_key, unit, baseline_milli, target_milli,
                                          started_at, due_on, status, closed_reason, created_at, deleted_at)
                        values (:id, :domain, :role, :title, :metric_key, :unit, :baseline_milli, :target_milli,
                                :started_at, :due_on, :status, :closed_reason, :created_at, :deleted_at)
                        """)
                .param("id", goal.id(), Types.VARCHAR)
                .param("domain", goal.domain().name(), Types.VARCHAR)
                .param("role", goal.role().name(), Types.VARCHAR)
                .param("title", goal.title(), Types.VARCHAR)
                .param("metric_key", goal.metricKey().name(), Types.VARCHAR)
                .param("unit", goal.unit(), Types.VARCHAR)
                .param("baseline_milli", goal.baselineMilli(), Types.INTEGER)
                .param("target_milli", goal.targetMilli(), Types.INTEGER)
                .param("started_at", text(goal.startedAt()), Types.VARCHAR)
                .param("due_on", text(goal.dueOn()), Types.VARCHAR)
                .param("status", goal.status().name(), Types.VARCHAR)
                .param("closed_reason", goal.closedReason(), Types.VARCHAR)
                .param("created_at", text(goal.createdAt()), Types.VARCHAR)
                .param("deleted_at", text(goal.deletedAt()), Types.VARCHAR)
                .update();
    }

    /** 只从 DRAFT 出发。返回 0 表示状态已经变了。 */
    public int activate(String id, Instant startedAt) {
        return jdbc.sql("""
                        update goal set status = 'ACTIVE', started_at = :started_at
                        where id = :id and status = 'DRAFT' and deleted_at is null
                        """)
                .param("started_at", text(startedAt), Types.VARCHAR)
                .param("id", id, Types.VARCHAR)
                .update();
    }

    /** 草稿和进行中都能关。返回 0 表示状态已经变了。 */
    public int close(String id, String reason) {
        return jdbc.sql("""
                        update goal set status = 'CLOSED', closed_reason = :reason
                        where id = :id and status <> 'CLOSED' and deleted_at is null
                        """)
                .param("reason", reason, Types.VARCHAR)
                .param("id", id, Types.VARCHAR)
                .update();
    }

    /** 软删。数据库层面也不允许删进行中的（service 已先拦一次）。 */
    public int softDelete(String id, Instant at) {
        return jdbc.sql("""
                        update goal set deleted_at = :at
                        where id = :id and status <> 'ACTIVE' and deleted_at is null
                        """)
                .param("at", text(at), Types.VARCHAR)
                .param("id", id, Types.VARCHAR)
                .update();
    }

    private Goal map(ResultSet rs, int rowNum) throws SQLException {
        return new Goal(
                rs.getString("id"),
                Domain.valueOf(rs.getString("domain")),
                GoalRole.valueOf(rs.getString("role")),
                rs.getString("title"),
                MetricKey.of(rs.getString("metric_key")),
                rs.getString("unit"),
                milliOrNull(rs, "baseline_milli"),
                milliOrNull(rs, "target_milli"),
                instantOrNull(rs, "started_at"),
                dateOrNull(rs, "due_on"),
                GoalStatus.valueOf(rs.getString("status")),
                rs.getString("closed_reason"),
                Instant.parse(rs.getString("created_at")),
                instantOrNull(rs, "deleted_at"));
    }

    private static Long milliOrNull(ResultSet rs, String column) throws SQLException {
        long value = rs.getLong(column);
        return rs.wasNull() ? null : value;
    }

    private static Instant instantOrNull(ResultSet rs, String column) throws SQLException {
        String raw = rs.getString(column);
        return raw == null ? null : Instant.parse(raw);
    }

    private static LocalDate dateOrNull(ResultSet rs, String column) throws SQLException {
        String raw = rs.getString(column);
        return raw == null ? null : LocalDate.parse(raw);
    }

    private static String text(Instant value) {
        return value == null ? null : value.toString();
    }

    private static String text(LocalDate value) {
        return value == null ? null : value.toString();
    }
}
