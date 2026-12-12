package com.actreflect.goal.app;

import com.actreflect.goal.domain.Goal;
import com.actreflect.goal.domain.GoalRole;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 应用层需要的存储能力。故意没有「通用 update」——能改的只有状态、关闭原因、软删时间。
 */
public interface GoalStore {

    List<Goal> findLive();

    List<Goal> findClosed();

    Optional<Goal> findById(String id);

    Goal findLiveByRole(GoalRole role);

    Goal findActiveByRole(GoalRole role);

    void insert(Goal goal);

    int activate(String id, Instant startedAt);

    int close(String id, String reason);

    int softDelete(String id, Instant at);
}
