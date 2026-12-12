package com.actreflect.body.domain;

import java.util.List;

/**
 * 4 周规则：连续 4 个自然周的最高负荷全等或递减 → 提示换变量。
 *
 * 它只给提示，不改目标、不降基线。原因很简单：周最高负荷横盘可能是撞了平台期，
 * 也可能是你这两周在减重、在补动作质量、在出差。系统看不到这些，所以它不下结论。
 */
public final class StallRule {

    public static final int WEEKS = 4;

    private StallRule() {
    }

    /** 缺任何一周的数据就返回 false——拿不全四张牌的时候不判输赢。 */
    public static boolean flat(List<WeeklyTop> weeks) {
        if (weeks.size() < WEEKS) {
            return false;
        }
        List<WeeklyTop> window = weeks.subList(weeks.size() - WEEKS, weeks.size());
        if (window.stream().anyMatch(week -> !week.hasData())) {
            return false;
        }
        for (int i = 1; i < window.size(); i++) {
            if (window.get(i).topMilli() > window.get(i - 1).topMilli()) {
                return false;
            }
        }
        return true;
    }
}
