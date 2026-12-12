package com.actreflect.shared;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 小数一律以「整数 ×1000」入库：SQLite 没有 DECIMAL，REAL 存价格会漂。
 * 这里只做三个方向：文本 → 千分整数、千分整数 → 文本、千分整数 → BigDecimal。
 */
public final class Scaled {

    private static final int SCALE = 3;

    private Scaled() {
    }

    public static long toMilli(BigDecimal value) {
        return value.movePointRight(SCALE).setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    /** 表单文本 → 千分整数；空白返回 null。带 % 或千分位逗号也能吃。 */
    public static Long parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().replace("%", "").replace(",", "").replace("，", "");
        try {
            return toMilli(new BigDecimal(normalized));
        } catch (NumberFormatException | ArithmeticException e) {
            throw new RuleViolation("「" + raw.trim() + "」不是一个数");
        }
    }

    public static long parseRequired(String raw, String field) {
        Long value = parse(raw);
        if (value == null) {
            throw new RuleViolation(field + "必须填");
        }
        return value;
    }

    public static BigDecimal of(long milli) {
        return BigDecimal.valueOf(milli, SCALE);
    }

    /** 千分整数 → 人看的文本，去掉尾巴上的零。 */
    public static String display(long milli) {
        if (milli == 0) {
            return "0";
        }
        return BigDecimal.valueOf(milli, SCALE).stripTrailingZeros().toPlainString();
    }
}
