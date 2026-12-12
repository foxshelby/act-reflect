package com.actreflect.body.domain;

import java.time.LocalDate;

/**
 * 一次训练 = 一个动作、一组参数。同一天练两个动作记两行，不合并——
 * 「周训练次数」按日期去重算，不会因此虚高。
 *
 * <p>{@code totalMilli} 是<b>总重</b>（含杠铃）。录入时页面填的是单边片重，
 * 按录入当时的杠铃配置换算成总重再落库——杠铃重量本身不入库，
 * 这样以后换了杠铃不会倒回去篡改历史。
 */
public record Workout(
        String id,
        LocalDate performedOn,
        Exercise mainLift,
        long totalMilli,
        Integer reps,
        Integer sets,
        String note) {
}
