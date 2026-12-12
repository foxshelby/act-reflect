package com.actreflect.decision.domain;

import java.math.BigDecimal;

/**
 * 决策象限的判定口径，只有这一处。
 *
 * <pre>
 * side = BUY  → ret = (cur - entry) / entry
 * side = SELL → ret = (entry - cur) / entry
 *
 *             thesis_held = YES      thesis_held = NO|UNCLEAR
 * ret &gt; 0  →  正确                  蒙对
 * ret ≤ 0  →  对，时运不济            明确错误
 * </pre>
 *
 * <p>只用整数算符号，不产生 {@code double}——entry 为正时 ret 的符号就是
 * {@code (cur - entry)} 或 {@code (entry - cur)} 的符号。
 */
public final class QuadrantRule {

    private QuadrantRule() {
    }

    public static Quadrant judge(Side side, long entryMilli, long currentMilli, ThesisHeld held) {
        if (entryMilli <= 0) {
            throw new IllegalArgumentException("入场价必须大于 0");
        }
        BigDecimal diff = side == Side.BUY
                ? BigDecimal.valueOf(currentMilli).subtract(BigDecimal.valueOf(entryMilli))
                : BigDecimal.valueOf(entryMilli).subtract(BigDecimal.valueOf(currentMilli));

        boolean madeMoney = diff.signum() > 0;
        boolean thesisHeld = held == ThesisHeld.YES;

        if (madeMoney) {
            return thesisHeld ? Quadrant.RIGHT : Quadrant.LUCKY;
        }
        return thesisHeld ? Quadrant.UNLUCKY : Quadrant.WRONG;
    }
}
