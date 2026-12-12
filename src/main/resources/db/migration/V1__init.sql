-- M1: 五张表。全部软删（deleted_at），小数统一存整数 ×1000（*_milli），时间存 UTC ISO-8601 文本。

create table goal
(
    id             text    primary key,
    domain         text    not null check (domain in ('BODY', 'FINANCE')),
    role           text    not null check (role in ('PRIMARY', 'SUPPORTING')),
    title          text    not null,
    metric_key     text    not null,
    unit           text    not null,
    baseline_milli integer,
    target_milli   integer,
    started_at     text,
    due_on         text,
    status         text    not null check (status in ('DRAFT', 'ACTIVE', 'CLOSED')),
    closed_reason  text,
    created_at     text    not null,
    deleted_at     text,

    -- 不变量 2：没有基线值不可能是 ACTIVE
    constraint ck_goal_active_needs_baseline
        check (status <> 'ACTIVE' or baseline_milli is not null)
);

-- 不变量 3：活跃目标最多 1 主攻 + 1 副攻
create unique index ux_goal_active_role
    on goal (role)
    where status = 'ACTIVE' and deleted_at is null;

create index ix_goal_live on goal (status, deleted_at);

create table body_metric
(
    id          text    primary key,
    metric      text    not null check (metric in ('WEIGHT', 'WAIST', 'SLEEP')),
    value_milli integer not null,
    measured_at text    not null,
    note        text,
    created_at  text    not null,
    deleted_at  text
);

create index ix_body_metric_metric on body_metric (metric, measured_at desc);

create table workout
(
    id           text    primary key,
    performed_on text    not null,
    main_lift    text    not null,
    load_milli   integer not null default 0,
    reps         integer,
    sets         integer,
    note         text,
    created_at   text    not null,
    deleted_at   text
);

create index ix_workout_performed_on on workout (performed_on desc);

create table decision
(
    id                text    primary key,
    instrument_code   text    not null,
    instrument_name   text    not null,
    side              text    not null check (side in ('BUY', 'SELL')),
    entry_price_milli integer not null,
    quantity_milli    integer,
    reason            text    not null,
    thesis_tag        text check (thesis_tag in ('FUNDAMENTAL', 'TECHNICAL', 'EVENT', 'HERD', 'GUT')),
    created_at        text    not null,
    deleted_at        text
);

create index ix_decision_created_at on decision (created_at);

create table decision_review
(
    id                  text    primary key,
    decision_id         text    not null references decision (id),
    current_price_milli integer not null,
    thesis_held         text    not null check (thesis_held in ('YES', 'NO', 'UNCLEAR')),
    note                text,
    reviewed_at         text    not null,
    created_at          text    not null,
    deleted_at          text
);

create index ix_decision_review_decision on decision_review (decision_id, reviewed_at);
