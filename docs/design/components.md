# 校圈详细设计规约（第 7 课评审稿）

[概要设计](README.md) · [数据库与约束](database.md) · [接口契约](../api/openapi.yaml) · [迭代计划](iteration-plan.md) · [测试计划](test-plan.md)

本文把概要设计细化到可拆分编码任务的粒度。下文的构件名为拟定的代码职责，接口操作名和类型对应 OpenAPI。调用方身份均由认证层提供。涉及的业务表和对应需求见[用例对照表](README.md#3-用例数据表与接口对照)。

## 公共处理规则

1. Vue 3 页面把资源编号、筛选条件和表单字段发送给控制器。服务端从登录凭证获取学生编号和权限，拒绝客户端额外指定操作人身份。登录无效返回 `401`，无权执行操作返回 `403`。
2. 控制器按契约校验格式、长度、必填字段及路径编号。业务服务检查对象归属、当前状态和时间。普通用户访问不可见正文返回 `404`。状态冲突返回 `409` 和可判断的业务错误码。
3. 写操作在业务服务划定的事务内完成。新增公开内容先取得 `content.id`，再写对应类型的业务表。任一步失败都回滚。数据库异常不得把 SQL、附言或举报材料写入返回体。
4. 查询从当前用户允许读取的记录出发，按角色构造响应。页面只在服务端确认成功后更新结果。网络中断导致结果不明时先重新查询，再决定是否重试。时间按 UTC 保存，页面按上海时区显示。

## A　结伴招募

| 构件与操作 | 输入 | 输出 | 核心职责 |
| --- | --- | --- | --- |
| `RecruitmentService` 的 `createRecruitment`、`closeRecruitment` | 发起者、`CreateRecruitment` 或招募编号与 `Closure` | `Recruitment` | 校验容量和未来截止时间。结束招募时写入原因及时间，并关闭待审批申请。 |
| `RecruitmentQuery` 的 `searchRecruitments`、`getRecruitment` | 校区、类别、开放状态或招募编号 | 招募列表或单条 `Recruitment` | 过滤隐藏内容并计算人数。只看招募中时排除已满、到期、已结束的招募。 |
| `ApplicationService` 的 `applyToRecruitment` | 申请人、招募编号、`CreateApplication` | `ApplicationReceipt` | 校验名额和申请人，防重复，写入申请和通知，按需创建推送任务。 |
| `ApplicationQuery` 的 `listApplications`、`getApplication`、`listMyApplications` | 当前身份、招募或申请编号、可选状态 | `Application` 或列表 | 发起者查看本招募队列，申请人查询本人申请，二者都不能从该对象取得联系方式。 |
| `RecruitmentService.approve` 对应 `approveApplication` | 发起者、招募编号、申请编号 | `Approval` | 串行处理同一招募的审批，最后一席只允许一次成功。 |
| `ConversationService` 的 `getPeerContact`、`sendMessage`、`listMessages` | 当前身份、申请编号、可选 `NewMessage` | `PeerContact`、`DirectMessage` 或消息列表 | 核验会话双方及已入队状态。对方授权且填写后才返回对方的联系方式。 |

### 最后一席的处理顺序

![发起者审批 301 与 302，后一个事务在锁释放后重新检查名额](diagrams/approval-sequence.svg)

[时序图源文件](diagrams/approval-sequence.puml) · [决策与备选方案](../adr/0002-last-seat.md) · [对应 SQL](database.md#最后一席的事务顺序)

```text
approve(actor, recruitmentId, applicationId)
  开启事务，按 recruitmentId 锁定招募
  招募不存在则回滚并返回 404，actor 不是发起者则回滚并返回 403
  按招募与申请两个编号查找申请，查不到则回滚并返回 404
  若申请已经获批，返回 ALREADY_APPROVED
  若申请已经失效，按记录返回 TEAM_FULL、RECRUITMENT_EXPIRED 或 RECRUITMENT_ENDED
  若招募已经结束，按结束原因返回对应冲突
  计算人数 = 1 + 已获批申请数
  锁内读取当前时间，招募中且已到期时执行到期关闭
    将剩余待审批申请置为 EXPIRED，提交关闭结果，再返回 RECRUITMENT_EXPIRED
  人数已达容量时拒绝审批，返回 TEAM_FULL
  仅将目标申请从 PENDING 改为 APPROVED，更新行数必须为 1
  若刚好占满，则将同一招募其余 PENDING 申请置为 FULL
  一起提交，返回申请状态、人数、容量和招募状态
```

除明确提交到期关闭外，冲突分支不写入数据并释放锁。更新行数异常时回滚。申请提交、定时到期和主动结束也先锁同一招募。结束后保留原有审批事实，未取消活动的已入队成员仍可使用既有会话。

## B　校园互助与招领

| 构件与操作 | 输入 | 输出 | 核心职责 |
| --- | --- | --- | --- |
| `HelpService` 的 `createHelp`、`replyToHelp` | `NewHelp`，或求助编号与 `NewReply` | `HelpPost` 或 `HelpReply` | 拒绝空白的所需帮助或回复。回复绑定原帖，发布时间由服务端记录。 |
| `HelpQuery` 的 `listHelp`、`getHelp`、`listMyHelp` | 当前身份和可选求助编号 | `HelpProgress` 列表或 `HelpPost` | 本人记录先按作者过滤。汇总回复数和最近回复时间，详情中过滤无权读取的正文。 |
| `HelpService` 的 `resolveHelp` | 求助编号、发起者与 `ResolveHelp` | `Resolution` | 校验发起者身份，按主键写一次解决记录。重复确认返回 `ALREADY_RESOLVED`。 |
| `FoundService` 的 `createFound`、`listFound`、`getFound`、`confirmClaim` | `NewFound` 或招领编号与当前身份 | `FoundPost` 或列表 | 只展示公开线索。发布者确认交还后写一次领取记录，重复确认返回 `ALREADY_CLAIMED`。 |

**进度算法。** 先根据求助编号查解决记录，存在则返回 `RESOLVED`。否则回复数为零时返回 `WAITING`，有回复时返回 `RESPONDED`。回复数为零时省略最新回复时间。有回复时即使已经解决，也保留最近回复时间。并发提交回复与确认解决时，两者分别记录，任何一条回复都不能把已解决的帖子改回已有回应。

**招领边界。** 核对特征由交接双方在线下核对。公开字段只含物品类别、校区、大致地点、拾到日期和领取途径。确认时读取招领帖并核对发布者，只有实际交还后才写入时间。列表和详情从同一领取记录推导状态。

## C　经验分享与检索

| 构件与操作 | 输入 | 输出 | 核心职责 |
| --- | --- | --- | --- |
| `ExperienceService` 的 `publishExperience` | 作者和 `NewExperience` | `ExperienceCard` | 同事务写内容、经验、标签关联，按类型与标签值复用已有标签。 |
| `ExperienceQuery` 的 `searchExperiences`、`getExperience` | 关键词、分类、排序与页码，或经验编号 | `SearchResults` 或 `ExperienceDetail` | 查询可见候选，批量读取有效数与核验依据，稳定排序后分页。 |
| `VerificationService` 的 `selfCheck`、`officialCheck` | 经验编号、作者或授权版主、可选 `OfficialCheck` | `Verification` | 作者仅能自查自己的经验。官方核验要求 `EXPERIENCE_REVIEW` 和公告链接或文件编号。 |
| `VoteService` 的 `markHelpful` | 学生编号和经验编号 | `VoteResult` | 复合主键防重复。已标记时返回原计数及 `alreadyMarked=true`。 |
| `FeedbackService` 的 `submitFeedback`、`reviewFeedback` | `NewFeedback` 或反馈编号与 `ReviewFeedback` | `Feedback` 或 `FeedbackDecision` | 限定说明长度，通知原作者。版主提交结论与依据，已核实的反馈再次处理返回 `FEEDBACK_CLOSED`。 |

**时效判定。** 写核验或反馈结论前，先锁所属经验行再写记录。详情查询对同一判定时刻取最近一次确认失效的时间，以及最新仍有效的各类核验。有效窗口采用左闭右开区间，到期时重新计算。

```text
若有确认失效记录，且没有晚于它的有效官方核验，返回 INVALID
否则，有 180 天内的有效官方核验时返回 OFFICIAL 和对应凭据
否则，有 90 天内的有效作者自查时返回 SELF 和自查记录
否则，若属于培养方案、选课规则、办事流程且发布超过 180 天，返回 WARNING
其余情况返回 NORMAL
```

待核实或未能核实的反馈不改变时效。原帖链接只供跳转查看。按有用度或时效排序先计算候选集合的排序键，再按发布时间和编号降序打破平局，最后截取每页 10 条。有效标记达到 10 人才展示精选。无匹配项返回空列表。

## D　举报与处置

| 构件与操作 | 输入 | 输出 | 核心职责 |
| --- | --- | --- | --- |
| `ReportService` 的 `createReport` | 举报人和 `NewReport` | `ReportReceipt` | 私下受理可见目标。同人同目标存在未结案记录时返回原编号，不同人的举报独立保存。 |
| `ReportQuery` 的 `listMyReports`、`getMyReport` | 当前身份和可选受理编号 | `MyReport` 或列表 | 在查询中限制本人，原帖隐藏后仍可查看自己的结案结果。 |
| `ModerationQuery` 的 `reviewQueue`、`getReviewFile` | 授权人员身份和可选受理编号 | `QueueItem` 列表或 `ReviewFile` | 只允许 `REPORT_HANDLE` 权限读取，队列只含待处理项。 |
| `ModerationService.close` 对应 `closeReport` | 当前身份、受理编号、`CloseReport` | `ReportResult` | 校验公开理由和处置权限。先锁内容再锁举报，复查状态，按下表写入。 |

| 锁内读取的事实 | 允许的结论 | 写入和通知 |
| --- | --- | --- |
| 目标仍可见 | `HIDE` 或 `KEEP` | 新建处置并按受理编号结案。首次隐藏生成一条作者通知。 |
| 已隐藏，原处置覆盖同一问题 | `LINKED` | 引用同一目标的既有处置编号，单独记录本次结案人、时间与理由。 |
| 已隐藏，另一个问题需独立核实 | `CONFIRMED_HIDDEN` 或 `UNVERIFIED_HIDDEN` | 写独立结论，省略处置编号，不改变原处置，不再通知作者。 |

同因或异因由有权处理人员核查材料后选择。服务器核对处置目标与举报目标是否一致，并检查结果是否符合当前可见性。状态不相容返回 `ACTION_CONFLICT`，重复结案返回 `REPORT_CLOSED`。隐藏操作与作者通知必须一起成功。不同举报人的私密材料不得进入公共查询和作者通知。

## 站内通知与推送

`NoticeService.enqueue` 接受申请、失效反馈或首次隐藏处置三种来源之一，返回通知编号。它参与来源业务的事务，以唯一来源防重复。`listNotices` 根据当前身份和来源归属，只返回本人可读取的 `ApplicationNotice`、`FeedbackNotice` 或 `ActionNotice` 列表。作者的处置通知只包含目标、结果、公开理由。

`PushWorker` 只处理开启了外部推送的申请通知。短事务领取到期任务并更新下次尝试时间，提交后才调用适配器。回执必须匹配原通知编号。回执丢失时使用同一编号重试，由接收方去重。探测与业务消息分开计数，具体重试间隔与故障处理见[推送约定](../api/README.md#外部推送适配器)。
