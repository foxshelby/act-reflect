package com.actreflect.decision.app;

import com.actreflect.decision.domain.Decision;
import com.actreflect.decision.domain.DecisionReview;

import java.util.List;
import java.util.Optional;

/** decision 模块要持久化的东西就这几种，读写都走这里。 */
public interface DecisionStore {

    void insert(Decision decision);

    Optional<Decision> findById(String id);

    /** 最近记录在前。 */
    List<Decision> recent(int limit);

    void insertReview(DecisionReview review);

    /** 一条决策的全部回看，最近一次在前。 */
    List<DecisionReview> reviewsOf(String decisionId);

    /** 所有回看，按 reviewed_on 倒序、created_at 倒序。数据量小，一次拉全比 N+1 省事。 */
    List<DecisionReview> allReviews();
}
