package com.actreflect.shared;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

public final class Now {

    private Now() {
    }

    /** 截到秒：写进库里的时间不带纳秒噪声，肉眼可读。 */
    public static Instant instant(java.time.Clock clock) {
        return clock.instant().truncatedTo(ChronoUnit.SECONDS);
    }
}
