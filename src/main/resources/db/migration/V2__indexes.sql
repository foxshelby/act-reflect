-- V2: 只补一个索引。表结构 V1 已经建全（body_metric / workout / decision / decision_review），
-- 这里不再重复建表——上一次就是在这里撞了 "table body_metric already exists"。
--
-- 为什么需要它：按动作查最近 N 周最高负荷走的是 (main_lift, performed_on)，
-- 只靠 performed_on 单列索引要扫全表再过滤动作。
create index if not exists ix_workout_lift on workout (main_lift, performed_on);
