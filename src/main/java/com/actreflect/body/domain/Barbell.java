package com.actreflect.body.domain;

/**
 * 杠铃总重的换算口径，只有这一处。
 * 杠铃重量存的时候不落库——按录入当时的配置算，换了杠铃也不会篡改历史。
 */
public record Barbell(long barMilli) {

    public long total(long perSideMilli) {
        return 2 * perSideMilli + barMilli;
    }
}
