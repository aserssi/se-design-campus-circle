# 校圈数据库设计

[概要设计](README.md) · [课堂展示](briefing.md) · [MySQL 建表脚本](schema.sql) · [数据库验证](verification.md)

采用 MySQL 8.4 和 InnoDB。共 22 张表、37 条外键。为便于投影，先看结伴流程的三张核心表，再按业务阅读完整关系。ER 图只列关键列，字段类型、约束和索引以建表脚本为准。

**读图方法**　PK 表示主键，FK 表示外键，UQ 表示唯一约束。关系线端点的双竖线表示恰好一个，圆圈加竖线表示零或一个，圆圈加分叉表示零到多个。同一张表在多幅图中出现时，指向同一份数据。

## 三张核心表

![学生发起多条招募、提交多条申请，招募接收多条申请](diagrams/er-core.svg)

[课堂三表图源](diagrams/er-core.puml)

| 表 | 主键与外键 | 关系和规则 |
| --- | --- | --- |
| 学生 `student` | `id` 为主键 | 一名学生可发起多条招募，也能申请加入其他人的招募。昵称只在这里维护。 |
| 招募 `recruitment` | `id` 为主键并引用公共内容编号，`owner_id` 引用学生 | 每条招募只有一个发起者。目标人数至少为 2，发起者占一席。 |
| 申请 `application` | `id` 为主键，`recruitment_id` 引用招募，`applicant_id` 引用学生 | 一条申请只属于一名申请人和一条招募。二者组合唯一，防止同一人重复申请。 |

例如，招募 42 的容量为 3，发起者和已通过的申请 300 占两席。301、302 都处于待审批状态，仍只算两人。301 获批后，人数为 3，302 因满员失效。当前人数始终按 **1 加上已通过的申请数** 计算，剩余名额等于容量减去当前人数。

## 最后一席的事务顺序

[并发审批时序图](components.md#最后一席的处理顺序) · [选择招募行锁的原因](../adr/0002-last-seat.md)

同一条招募的申请、审批、手动结束及自动到期处理统一先锁招募，再操作申请。事务采用 `READ COMMITTED`。在锁内重新取数据库当前时间，避免排队等锁时已经越过截止时间。

```sql
SET TRANSACTION ISOLATION LEVEL READ COMMITTED;
START TRANSACTION;
SELECT owner_id, capacity, deadline, ended_at, end_code
  FROM recruitment WHERE id = 42 FOR UPDATE;
SELECT UTC_TIMESTAMP(3) AS checked_at;
SELECT status FROM application
 WHERE recruitment_id = 42 AND id = 301 FOR UPDATE;
SELECT 1 + COUNT(*) AS member_count
  FROM application WHERE recruitment_id = 42 AND status = 'APPROVED';
```

业务层先核对登录人是否为发起者、申请是否属于该招募。越权或编号不匹配时回滚。对已批准、已满、已结束、已到期的请求分别给出冲突原因。开放招募到期时，先完成到期关闭并提交，再返回到期提示。只有仍在招募且存在空位的待审批申请能进入更新分支。

以下是 **只剩一席且 301 先取得锁** 时的成功分支，接续上面的事务。第一条更新必须恰好影响一行，否则回滚。若尚有多个空位，只批准本次申请，跳过第二条更新。

```sql
UPDATE application SET status = 'APPROVED', decided_at = UTC_TIMESTAMP(3)
 WHERE recruitment_id = 42 AND id = 301 AND status = 'PENDING';
UPDATE application SET status = 'FULL', decided_at = UTC_TIMESTAMP(3)
 WHERE recruitment_id = 42 AND status = 'PENDING';
COMMIT;
```

302 等待招募锁释放后重新读取，看到 `FULL`，返回 `409 TEAM_FULL`。事务内不等待推送服务。锁等待超时或死锁时回滚整个事务，允许有限次数重试，每次都从读取招募开始。参见 [MySQL 锁定读](https://dev.mysql.com/doc/refman/8.4/en/innodb-locking-reads.html)。

## 完整关系分图

### A 结伴和站内联系

![招募与申请及站内消息](diagrams/er-a.svg)

[图源](diagrams/er-a.puml)　`content` 提供全局内容编号和发布时间，`recruitment` 保存业务属性。招募状态先看是否有结束记录，再判断人数是否已满，余下的招募按截止时间区分开放和到期。自动任务只结束仍在招募且到期的记录，筛选及写入时也检查截止时间。

发起者的授权保存在招募中，申请人的授权保存在申请中。仅加密保存自愿提供且已授权的联系方式，响应逐方判断。`direct_message` 以申请编号定位会话，发送者必须是对应双方之一。申请未获准或活动已取消时不开放联系入口。

### B 校园互助和招领

![求助帖与回复、解决记录，招领帖与领取记录](diagrams/er-b.svg)

[图源](diagrams/er-b.puml)　一个求助帖有零到多条回复，最多一条解决记录。`help_resolution.post_id` 同时是主键和外键，解决与否不依赖回复数。最新回复时间取回复关联内容的发布时间。招领同理，以 `claim_record.post_id` 限制至多一次确认。物品校区与大致地点分开，认领核对细节不入公开表。

### C 经验与检索

![经验和分类标签多对多，学生和经验通过有效标记关联](diagrams/er-c.svg)

[图源](diagrams/er-c.puml)　`tag` 以种类和标签值联合去重。`experience_tag` 以两个外键组成主键，同一标签可跨经验复用。发布时为课程、院系、经验类型各关联一个标签。检索先按标签取交集，再匹配关键词，按页批量获取详情。时效排序先按官方核验、作者自查、常态、预警、已失效分组，再按发布时间和编号降序排列。`experience_vote` 的复合主键保证每名学生每帖只计一次。达到 10 人显示精选，同票按发布时间降序，再按编号降序保证分页稳定。

### C 时效核验和纠错

![核验记录、反馈与版主处理结论](diagrams/er-checks.svg)

[图源](diagrams/er-checks.puml)　原帖引用链接归 `experience.original_url`。官方核验另需公告链接或文件编号。核验可多次发生，每条反馈最多有一条核实结论。核验与确认失效按同一经验编号串行写入，时间相同时优先保留失效提示。

1. 若有已确认失效的反馈，且没有晚于最近一次确认的有效官方核验，展示失效提示。
2. 否则取最新有效的官方核验，其有效窗口为 180 天。无有效官方记录时再取最新有效的作者自查，自查有效 90 天。
3. 两者均无时，培养方案、选课规则、办事流程三类发布超过 180 天触发预警，其他情况常态展示。原作者自查不能清除已确认的失效状态。

### D 举报与处置

![举报和内容处置的关系，授权人员逐条结案](diagrams/er-d.svg)

[图源](diagrams/er-d.puml)　`role_grant` 区分 `EXPERIENCE_REVIEW` 和 `REPORT_HANDLE`。`report` 以受理编号为主键。一次举报最多有一个结案结果，结案人、结论、公开理由和结案时间必须一起填写。不同举报可关联同一条隐藏处置。

- 未结案时 `open_slot` 计算为 1，结案后为 NULL。举报人、目标和该列组成唯一索引，避免同人同目标同时出现两条待处理记录。
- 仅隐藏动作把 `hide_slot` 计算为 1。内容编号和该列联合唯一，保留决定可有多次，隐藏最多一次。两个生成列都只用于约束，利用 [MySQL 唯一索引对 NULL 的处理](https://dev.mysql.com/doc/refman/8.4/en/create-index.html)。
- 结案先锁内容再锁举报。服务核对目标一致性和原处置范围。首次隐藏写入处置及一条作者通知。同因关联使用原处置编号，异因独立复核只写本条结论。公开读路径排除已有隐藏处置的目标，私密举报结果仍可查询。

### 站内通知与推送

![申请、反馈和隐藏操作三种来源共用站内通知，推送任务可选](diagrams/er-notice.svg)

[图源](diagrams/er-notice.puml)　`notice` 的三列来源外键恰好一列有值，每列唯一。申请通知归招募发起者，反馈通知归经验作者，首次隐藏的通知归内容作者。开启外部推送的申请通知另有一条 `push_outbox`，主键就是通知编号。服务每次重试使用同一编号。通知只保留来源，读取时按接收人的权限组装内容。

## 规范化与约束边界

| 检查 | 具体处理 |
| --- | --- |
| 第一范式 | 一条申请、一条回复、一个标签关联各占一行，避免在字段中拼接编号列表。 |
| 第二范式 | `experience_vote` 的标记时间由学生和经验共同决定。学生昵称、经验标题各自保留在主表。 |
| 第三范式 | 招募与申请只通过外键引用学生。修改昵称只更新 `student`。当前人数、回复数、有效数和时效提示按事实推导。 |
| 跨表规则 | 主外键、唯一和检查约束负责行级一致性。内容类型必须对应唯一的业务子表、授权校验、申请人与发起者不同、审批不得超员及同因处置的目标匹配由应用事务保证。 |

数据库时间按 UTC 写入，接口用含时区的时间，页面按上海时区展示。默认截止时间为当地日期加 7 天的 23:59。拾到日期使用 `DATE`，不做时区偏移。
