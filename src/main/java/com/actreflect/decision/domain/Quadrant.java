package com.actreflect.decision.domain;

/**
 * 四个格子。重点不是「赚了没」，是「理由对不对、结果跟没跟上」。
 * 蒙对和明确错误是同一种病：理由没兑现。
 */
public enum Quadrant {
    RIGHT("正确", "理由兑现了，价格也跟上了"),
    LUCKY("蒙对", "赚了，但当初的理由没兑现"),
    UNLUCKY("对，时运不济", "理由兑现了，价格没跟上"),
    WRONG("明确错误", "理由没兑现，价格也没跟上");

    private final String label;
    private final String gloss;

    Quadrant(String label, String gloss) {
        this.label = label;
        this.gloss = gloss;
    }

    public String getLabel() {
        return label;
    }

    public String getGloss() {
        return gloss;
    }
}
