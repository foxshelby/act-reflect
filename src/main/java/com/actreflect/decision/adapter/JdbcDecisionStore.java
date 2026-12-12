package com.actreflect.decision.adapter;

import com.actreflect.decision.app.DecisionStore;
import com.actreflect.decision.domain.Decision;
import com.actreflect.decision.domain.DecisionReview;
import com.actreflect.decision.domain.Side;
import com.actreflect.decision.domain.ThesisHeld;
import com.actreflect.decision.domain.ThesisTag;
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

/** 只有插入和查询。决策和回看都不提供 update、也不提供 delete。 */
@Repository
public class JdbcDecisionStore implements DecisionStore {

    private static final String DECISION_COLS = """
            id, instrument_code, instrument_name, side, entry_price_milli,
            quantity_milli, reason, thesis_tag, created_at""";

    private static final String REVIEW_COLS = """
            id, decision_id, current_price_milli, thesis_held, note, reviewed_at, created_at""";

    private final JdbcClient jdbc;
    private final RowMapper<Decision> decisionMapper = this::mapDecision;
    private final RowMapper<DecisionReview> reviewMapper = this::mapReview;

    public JdbcDecisionStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(Decision decision) {
        jdbc.sql("insert into decision (" + DECISION_COLS + ")"
                        + " values (:id, :code, :name, :side, :entry, :qty, :reason, :tag, :createdAt)")
                .param("id", decision.id(), Types.VARCHAR)
                .param("code", decision.instrumentCode(), Types.VARCHAR)
                .param("name", decision.instrumentName(), Types.VARCHAR)
                .param("side", decision.side().name(), Types.VARCHAR)
                .param("entry", decision.entryPriceMilli(), Types.BIGINT)
                .param("qty", decision.quantityMilli(), Types.BIGINT)
                .param("reason", decision.reason(), Types.VARCHAR)
                .param("tag", decision.thesisTag().name(), Types.VARCHAR)
                .param("createdAt", decision.createdAt().toString(), Types.VARCHAR)
                .update();
    }

    public Optional<Decision> findById(String id) {
        return jdbc.sql("select " + DECISION_COLS + " from decision"
                        + " where id = :id and deleted_at is null")
                .param("id", id, Types.VARCHAR)
                .query(decisionMapper)
                .optional();
    }

    public List<Decision> recent(int limit) {
        return jdbc.sql("select " + DECISION_COLS + " from decision"
                        + " where deleted_at is null"
                        + " order by created_at desc, rowid desc limit :limit")
                .param("limit", limit, Types.INTEGER)
                .query(decisionMapper)
                .list();
    }

    public void insertReview(DecisionReview review) {
        jdbc.sql("insert into decision_review (" + REVIEW_COLS + ")"
                        + " values (:id, :decisionId, :price, :held, :note, :reviewedAt, :createdAt)")
                .param("id", review.id(), Types.VARCHAR)
                .param("decisionId", review.decisionId(), Types.VARCHAR)
                .param("price", review.currentPriceMilli(), Types.BIGINT)
                .param("held", review.thesisHeld().name(), Types.VARCHAR)
                .param("note", review.note(), Types.VARCHAR)
                .param("reviewedAt", review.reviewedOn().toString(), Types.VARCHAR)
                .param("createdAt", review.createdAt().toString(), Types.VARCHAR)
                .update();
    }

    public List<DecisionReview> reviewsOf(String decisionId) {
        return jdbc.sql("select " + REVIEW_COLS + " from decision_review"
                        + " where decision_id = :decisionId and deleted_at is null"
                        + " order by reviewed_at desc, created_at desc, rowid desc")
                .param("decisionId", decisionId, Types.VARCHAR)
                .query(reviewMapper)
                .list();
    }

    public List<DecisionReview> allReviews() {
        return jdbc.sql("select " + REVIEW_COLS + " from decision_review"
                        + " where deleted_at is null"
                        + " order by reviewed_at desc, created_at desc, rowid desc")
                .query(reviewMapper)
                .list();
    }

    private Decision mapDecision(ResultSet rs, int rowNum) throws SQLException {
        long quantityRaw = rs.getLong("quantity_milli");
        Long quantity = rs.wasNull() ? null : quantityRaw;
        return new Decision(
                rs.getString("id"),
                rs.getString("instrument_code"),
                rs.getString("instrument_name"),
                Side.valueOf(rs.getString("side")),
                rs.getLong("entry_price_milli"),
                quantity,
                rs.getString("reason"),
                ThesisTag.valueOf(rs.getString("thesis_tag")),
                Instant.parse(rs.getString("created_at")));
    }

    private DecisionReview mapReview(ResultSet rs, int rowNum) throws SQLException {
        return new DecisionReview(
                rs.getString("id"),
                rs.getString("decision_id"),
                rs.getLong("current_price_milli"),
                ThesisHeld.valueOf(rs.getString("thesis_held")),
                rs.getString("note"),
                LocalDate.parse(rs.getString("reviewed_at").substring(0, 10)),
                Instant.parse(rs.getString("created_at")));
    }
}
