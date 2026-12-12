package com.actreflect.decision.domain;

import java.time.Instant;

/**
 * 一条决策记录。{@code reason} 落库之后没有任何更新路径——
 * 想补充就再记一条新决策，原话永远留在原处。
 */
public record Decision(
        String id,
        String instrumentCode,
        String instrumentName,
        Side side,
        long entryPriceMilli,
        Long quantityMilli,
        String reason,
        ThesisTag thesisTag,
        Instant createdAt) {
}
