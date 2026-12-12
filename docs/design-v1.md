# act-reflect 设计定稿 v1

> 单人自用的「目标推进」系统。核心不是记录，而是把「当时的判断」和「事后的结果」分开存放，让复盘能成立。
> 本文档是动代码前的最后一份口径，字段、约束、页面、包结构以本文为准。

---

## 1. 系统定位

| 项 | 内容 |
|---|---|
| 用户 | 1 人（本人） |
| 部署 | 本机，单进程，绑 `127.0.0.1`，无登录 |
| 领域 | 身体（训练/围度）、财务（A 股买卖判断） |
| 核心闭环 | 轻量记录 → 不排期 → 自己发起回看 → 4 周不动就换变量 |
| 明确不是 | 投资模拟盘、健身 App、习惯打卡器、量化系统 |

## 2. 设计原则

1. **记录成本优先**。一次录入 ≤30 秒。任何字段只要会让人放弃录入，就砍掉。
2. **不排期**。系统不生成"到期任务"、不发通知、不算连续天数。回看由人发起。
3. **只增不改**。用户输入的原始值永不 UPDATE。修正靠新增记录，删除一律软删。
4. **指标必须低噪音**。身体主指标用「主项负荷」而不是体重；财务主指标用「判断正确率」而不是收益率。
5. **系统不评判你**。没有红点、没有鼓励语、没有 streak。只显示数字和事实。

## 3. 数据模型

SQLite。5 张表，全部带 `deleted_at`（软删）。

### 3.1 存储约定（重要）

- **小数统一存「整数 ×1000」**，列名加 `_milli`。原因：SQLite 无 DECIMAL，`REAL` 存价格和重量会漂；整数是唯一同时满足「精确」和「可排序可聚合」的表示。Java 侧在边界处换算成 `BigDecimal`。
- 时间统一存 ISO-8601 带偏移（`2026-12-12T21:00:00+08:00`），展示固定用 `Asia/Shanghai`。
- 主键 `TEXT`（UUID，应用侧生成），为将来离线/多端预留幂等性。

### 3.2 goal

```sql
create table goal (
  id             text primary key,
  domain         text    not null check (domain in ('BODY','FINANCE')),
  role           text    not null check (role in ('PRIMARY','SUPPORTING')),
  title          text    not null,
  metric_key     text    not null,
  unit           text    not null,
  baseline_milli integer,            -- null → 只能 DRAFT
  target_milli   integer,
  started_at     text,               -- null → DRAFT
  due_on         text,               -- started_at + 90 天
  status         text    not null check (status in ('DRAFT','ACTIVE','CLOSED')),
  closed_reason  text,
  created_at     text    not null,
  deleted_at     text
);

-- 全系统最多 1 个主攻 + 1 个副攻同时活跃
create unique index ux_goal_active_role
  on goal(role) where status = 'ACTIVE' and deleted_at is null;
```

`metric_key` 取值（枚举，不做用户自定义）：

| metric_key | 单位 | 域 | 说明 |
|---|---|---|---|
| `body.squat_load` | kg | BODY | 主项负荷（总重） |
| `body.waist` | cm | BODY | 腰围 |
| `body.weekly_sessions` | 次 | BODY | 每周训练次数 |
| `finance.hit_rate` | % | FINANCE | 已回看记录中的判断正确率 |
| `finance.review_coverage` | 条/月 | FINANCE | 回看覆盖数 |

> `finance.hit_rate` 需 ≥20 条已回看样本才有统计意义；不足时页面显示"样本不足"，不出百分比。

### 3.3 body_metric

```sql
create table body_metric (
  id          text    primary key,
  metric      text    not null check (metric in ('WEIGHT','WAIST','SLEEP')),
  value_milli integer not null,
  measured_at text    not null,
  note        text,
  created_at  text    not null,
  deleted_at  text
);

create index ix_body_metric on body_metric(metric, measured_at);
```

`SLEEP` 的值单位是小时（`7.5 h` → `7500`）。**该字段允许长期为空**——如果实际做不到每天填，就不填，系统不提示、不计算完成率。

### 3.4 workout

```sql
create table workout (
  id           text    primary key,
  performed_on text    not null,          -- yyyy-MM-dd
  main_lift    text    not null,          -- 自由文本：深蹲 / 硬拉 / 引体
  load_milli   integer not null,          -- 总重 kg；自重动作填 0
  reps         integer not null,
  sets         integer not null,
  note         text,
  created_at   text    not null,
  deleted_at   text
);

create index ix_workout_lift on workout(main_lift, performed_on);
```

- **一次训练只记一行**：主项 + 负荷 + 组×次。辅助动作不记。
- `load_milli` 存**总重**。UI 允许输入单边片重，按 `2 × 单边 + 杠重` 换算后落库；杠重是应用配置（默认 20kg），不入库。
- 「负荷」的派生值：`load_milli > 0` 用 `load_milli`；`load_milli = 0`（自重动作）用 `reps`。
- 不做动作库、不做枚举——`main_lift` 是自由文本。一旦枚举就要维护，维护收益为零。

> **落地记录（M2），此处与原设计有两处偏差，都有原因：**
>
> 1. `main_lift` **改成了枚举**（`Exercise`：深蹲 / 卧推 / 硬拉 / 推举 / 划船 / 引体）。
>    原设计说自由文本，但 4 周规则要按动作分组比较，自由文本里一个错字（「深蹲」vs「深蹲 」）
>    就会把同一个动作劈成两条互不相干的序列——正是这条规则要防的那种失败。
> 2. `reps` / `sets` **允许为空**（V1 建表时就是 nullable）。不想填次数就不填，系统不逼，
>    也不把空值当 0 参与计算。原来的 `not null` 会逼人填一个假数字。
>
> 另外：`load_milli` 存总重的口径不变，换算发生在 `BodyService`——单边片重不落库。
> M2 只加了索引（`V2__indexes.sql`），表结构沿用 V1，**没有再建一遍表**
> （第一次迁移就是在这里撞了 `table body_metric already exists`）。
> `/body` 上先只列 4 周——4 周规则要的就是这 4 个格子，8 周趋势等有数据了再看要不要加。

### 3.5 decision

```sql
create table decision (
  id                text    primary key,
  instrument_code   text    not null,      -- 6 位代码
  instrument_name   text    not null,
  side              text    not null check (side in ('BUY','SELL')),
  entry_price_milli integer not null,
  quantity_milli    integer,               -- 选填，不影响任何判定
  reason            text    not null,      -- 不可编辑
  thesis_tag        text    not null check (thesis_tag in
                      ('FUNDAMENTAL','TECHNICAL','EVENT','HERD','GUT')),
  created_at        text    not null,
  deleted_at        text
);

create index ix_decision_time on decision(created_at);
```

`reason` 是**唯一一条硬约束**：应用层没有任何更新它的 API。想补充就追加一条新 `decision`，原话永远留在原处。

`thesis_tag` 五个值：业绩 / 技术形态 / 事件驱动 / 跟风 / 直觉。

### 3.6 decision_review

```sql
create table decision_review (
  id                  text    primary key,
  decision_id         text    not null references decision(id),
  current_price_milli integer not null,
  thesis_held         text    not null check (thesis_held in ('YES','NO','UNCLEAR')),
  note                text,
  reviewed_at         text    not null,
  created_at          text    not null,
  deleted_at          text
);

create index ix_review_decision on decision_review(decision_id);
```

一条 `decision` 可以有多条 `review`（一对多）。第二次回看往往比第一次有价值，所以不做"回看即关闭"。

> 落地记录（M3）：回看日期不能早于决策记录那天，也不能是未来——这两条在 `DecisionService` 里拦。象限统计只看最近一次回看，所以「第二次回看」会覆盖第一次对象限的贡献，但两条记录都留在 `decision_review` 里。

## 4. 关键不变量

| # | 规则 | 落点 |
|---|---|---|
| 1 | `reason` 不可 UPDATE | 应用层无更新接口 |
| 2 | `baseline_milli` 为空时 `status` 只能是 `DRAFT` | 激活时校验 |
| 3 | 同时最多 1 个 `PRIMARY` + 1 个 `SUPPORTING` 活跃 | 部分唯一索引 |
| 4 | 删除一律软删，`deleted_at` 非空的行从所有列表与统计中排除 | 仓储层统一过滤 |
| 5 | 一条 decision 至少有一次 review 才进入象限统计 | 统计口径 |
| 6 | 小数一律经 `_milli` 换算，代码里不出现 `double` | `Scaled` 工具类 + 审查 |

## 5. 派生计算

全部在 Java 侧算，不写进 SQL。

**决策象限**（不需要行情、不需要时间窗）：

```
side = BUY  → ret = (cur - entry) / entry
side = SELL → ret = (entry - cur) / entry

            thesis_held = YES      thesis_held = NO|UNCLEAR
ret > 0  →  正确                  蒙对
ret ≤ 0  →  方法对，时运不济        明确错误
```

**等待天数** = `reviewed_at - decision.created_at`，不存库。

**回看入口**（三个，缺一不可）：

1. 等最久——按 `created_at` 升序，取从未回看的记录
2. 随机 5 条——解决"只回看成功案例"的抽样偏差
3. 上次判定为错——`thesis_held = NO` 或有 review 且 `ret < 0` 的记录

> 注：最初设想的"按浮动盈亏排序"在无行情接口时不可得——未回看的记录没有当前价。因此该入口改为"上次判定为错的"，只在已回看集合内成立。

**4 周规则**（身体）：`main_lift` 最近 4 个自然周的周最高负荷全部相等或递减 → 页面出一句"建议换一个变量（加次数 / 减组数 / 换动作 / 加睡眠）"，不自动改目标。

**8 周训练频次**：最近 8 个自然周中，有训练记录的周数 / 8。用滑动窗口，不用 streak。

## 6. 页面（4 个）

| 路由 | 内容 | 关键设计 |
|---|---|---|
| `/setup` | 建目标、填基线 | `DRAFT` 状态**只显示"还缺哪几个数"**，不显示进度条、不显示鼓励语 |
| `/today` | 记一笔：三个数字 + 一行训练 | 顶部一行纯文字：`从未回看的决策 N 条`。无红点、无弹窗 |
| `/body` | 主项负荷、腰围、周训练次数三条趋势 | 8 周滑动窗口；4 周不涨时出建议 |
| `/decisions` | 列表 + 新增 + 回看 + 象限分布 | 回看表单只有三项：当前价、理由是否被验证、一句话 |

录入不校验、不拦截（软提示可以，硬阻断不行）。

## 7. Java 侧结构

### 7.1 技术选型

| 项 | 选择 | 理由 |
|---|---|---|
| JDK | 17 | 本机只有 17，records/sealed 够用；虚拟线程不需要（连接池就是 1 条连接） |
| 框架 | Spring Boot 3.3 | 单体够用 |
| 持久化 | `JdbcClient`（不用 Spring Data JDBC） | 5 张表、SQL 全手写更好读；Spring Data JDBC 对「应用侧生成主键」的 isNew 判定会多绕一层 |
| 数据库 | SQLite (`sqlite-jdbc`) + Flyway | 单用户、零运维、备份就是拷文件 |
| 视图 | Thymeleaf + htmx | 服务端渲染，无前端构建链 |
| 构建 | Maven | — |
| 测试 | JUnit 5 + AssertJ + ArchUnit | 含依赖方向约束 |

不引入：Spring Modulith（对此体量是多余依赖，ArchUnit 一条规则足够）、Lombok（用 records）、任何行情 SDK。

> 落地记录（M1）：`metric_key` 存的是**枚举名本身**（`BODY_SQUAT_LOAD`、`FINANCE_HIT_RATE`），不再另设 `code` 字段——枚举名已经在代码里定死了，再加一层 code 只会多一个要同步的地方。

> 落地记录（M3）：象限判定用**整数差值判符号**（`cur - entry` 或 `entry - cur`，entry 为正时 ret 的符号就是它的符号），不产生 `double`。回看日期在库里是 `reviewed_at`，领域对象里是 `LocalDate reviewedOn`——回看只需要日期，不需要时分。一条决策的象限**只认最近一次回看**，历史回看全部保留但不再参与统计。

### 7.2 包结构与依赖方向

```
com.actreflect
├─ shared/      ClockConfig, Ids, Scaled, Timestamps
├─ goal/        domain: Goal, Domain, GoalRole, GoalStatus
│               app:    GoalService, BaselineGate
│               adapter: GoalRepository, SetupController
├─ body/        domain: BodyMetric, MetricType, Workout, Load
│               app:    BodyService, TrendService, PlateauRule
│               adapter: BodyRepository, BodyController
├─ decision/    domain: Decision, Side, ThesisTag, Review, Quadrant
│               app:    DecisionService, ReviewService, QuadrantRule, SamplingService
│               adapter: DecisionRepository, DecisionController
└─ review/      app:    BannerService, DigestService
                adapter: ReviewController
```

依赖方向（ArchUnit 断言）：

```
decision → shared
body     → shared
goal     → shared
review   → goal, body, decision, shared
```

禁止反向依赖，禁止 `adapter` 被 `app` 依赖。

### 7.3 配置

```yaml
act-reflect:
  zone: Asia/Shanghai
  barbell-kg: 20
  currency: CNY
  db: ./data/act-reflect.db
  backup-retention-days: 14
```

`Clock` 必须注入（`@Bean Clock clock()`），否则跨零点、等待天数、4 周窗口都无法测试。

## 8. 实现顺序

每个里程碑结束时系统都能独立使用，不做"全部做完才能跑"。

| # | 内容 | 验收 |
|---|---|---|
| M1 | 骨架 + Flyway 建表 + `goal` + `/setup` | 能建一个 `DRAFT` 目标；基线填齐后变 `ACTIVE` |
| M2 | `body_metric` + `workout` + `/body` | 能录入并看到 4 周趋势；4 周规则提示生效 |
| M3 | `decision` + `decision_review` + `/decisions` | 能记录判断、回看、看到象限分布 |
| M4 | `/today` + 三个回看入口 + 随机 5 条 | 首页能显示"从未回看 N 条" |
| M5 | JSON/CSV 导出 + 每日备份 | 数据可完整带走 |

## 9. 非目标

多用户与登录、移动端、行情接口、通知/邮件、训练计划与课表、饮食与卡路里、AI 建议、云同步、任何排行榜。

## 10. 待定（不影响开工）

1. `thesis_tag` 五个值是否需要增减——先按五个跑 100 条记录再评估。
2. 主项是否限定为"同一时间只有一个动作"——跨动作比较没有意义，但换动作是常态，倾向不限制、只在趋势页按 `main_lift` 分组画线。
3. 是否需要"判断档案"页（按 tag 看正确率）——M3 之后按需加，先合到 `/decisions` 的筛选里。
