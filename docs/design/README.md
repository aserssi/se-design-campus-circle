# 校圈概要设计规约

**第 6 课评审稿 v0.1**　依据 [SRS v1.0](../srs.md) 和 [需求分析规约 v1.0](../requirements-analysis.md) 编制。概要设计尚未取得教师签字，当前版本保留在[草稿 PR #39](https://github.com/aserssi/se-design-campus-circle/pull/39)。

[课堂展示](briefing.md) · [主讲稿与答疑](talk.md) · [架构选型](../adr/0001-layered-monolith.md) · [审批并发决策](../adr/0002-last-seat.md) · [数据库 ER 图](database.md) · [API 契约](../api/README.md) · [验证记录](verification.md)

### 第 6 课提交材料

| 交付项 | 核对入口 | 进度 |
| --- | --- | --- |
| 概要设计规约 | 本页的系统架构、[数据库 ER 图](database.md)及[接口说明](../api/README.md) | 评审稿已齐，待教师确认 |
| 架构决策记录 | [ADR-0001 分层单体](../adr/0001-layered-monolith.md)、[ADR-0002 并发审批](../adr/0002-last-seat.md) | 已随 PR 提交 |
| API 契约 | [OpenAPI 3.0.3](../api/openapi.yaml)、[检查结果](verification.md#契约与追溯) | 已校验，随 PR 提交 |

下次课讨论材料包括[构件级详细设计](components.md)、[迭代计划](iteration-plan.md)和[测试计划](test-plan.md)，均为草稿。实际评审与合并以 PR 状态为准。

## 1. 系统边界与架构

校圈服务于同济在校学生。学生通过网页发起结伴、求助、招领、查阅经验和举报内容。经验核验和举报处置使用相互独立的授权。当前已建模的外部业务依赖是可选推送服务。校圈身份接入与凭证签发方案另行确认。

![校圈架构图，Vue 3 通过 HTTPS 调用 Spring Boot，业务数据进入 MySQL，推送任务在事务提交后投递](diagrams/architecture.svg)

[架构图源文件](diagrams/architecture.puml) · [ADR-0001　分层单体的理由和代价](../adr/0001-layered-monolith.md)

前后端分离，四个业务模块打成一个 Spring Boot 部署包。自上而下的调用在应用内完成。网页端只调用已声明的接口，无法直接访问数据库或推送服务。

| 层次 | 职责 | 以审批申请为例 |
| --- | --- | --- |
| Vue 3 页面 | 表单、列表、状态展示和错误提示 | 用户点击同意。收到名额已满的结果后刷新进度。 |
| 接口层 | 从登录凭证确定身份，校验参数，按角色选择输出字段 | 接收招募编号和申请编号，拒绝客户端传入审批人身份。 |
| 业务层 | 检查权限与对象归属，决定状态变化及事务范围 | 确认发起者身份、截止时间和空位，再批准或拒绝。 |
| 数据访问层 | 封装查询、锁定与写入，执行唯一约束 | 锁定招募行，读取已获批申请数，写回审批结果。 |

### 模块如何协作

| 模块 | 拥有的业务规则 | 向其他模块提供或请求的能力 |
| --- | --- | --- |
| A 结伴 | 招募有效性、申请审批、单向授权、站内联系 | 创建站内申请通知。读取招募时检查内容可见性。 |
| B 互助与招领 | 发布、回复、进度、确认解决与确认领取 | 求助、回复与招领分别取得内容编号，供举报定位。 |
| C 经验 | 分类检索、去重标记、时效判定、反馈核实 | 提交反馈后通知原作者。版主核验使用专门权限。 |
| D 社区管理 | 私密受理、逐条结案、隐藏内容、隔离举报材料 | 为 A、B、C 提供可见性判断。向作者只发送可公开的结果。 |

身份模块提供当前学生编号与已授予的角色。各模块只通过明确的应用接口获取其他模块的数据。D 通过内容编号和类型查询授权范围内的原文，不能借审核权限读取结伴申请附言或私信。隐藏后公开列表和直接访问路径都不再展示原文，举报者仍可按受理编号查询自己的结论。

## 2. 从用例到实现边界

### 一条申请如何变成一个席位

以招募 42 为例，目标人数为 3。发起者占一席，另有一人已获批。学生丙、丁分别提交申请 301 和 302。以下编号均为示例。

1. **提交申请。** 服务校验招募归属、有效期及剩余席位。以招募编号和申请人编号去重，在同一事务写入申请、站内通知及按需生成的推送任务。此时人数仍是 2/3。
2. **审批。** 发起者几乎同时批准两条申请。两个事务都先锁招募 42，再读取申请状态和最新人数。若 301 先取得最后一席，系统写入 `APPROVED`，把其他待审批记录改为 `FULL`，一起提交。302 的请求读到满员，返回 `409 TEAM_FULL`。反过来也是只批准一人。
3. **联系方式。** 入队后按对方的授权单独判断是否返回联系方式。未填写仍可站内联系。未获准者和无关学生不能查看他人的私密申请。每个接口都在服务端检查身份。
4. **结束。** 招募中到期、发起者主动结束和满员导致的申请失效分别记录为 `EXPIRED`、`CLOSED`、`FULL`。成队后若未取消活动，主动结束仍保留既有站内联系。

[三表关系与事务顺序](database.md#最后一席的事务顺序) · [并发审批时序图](components.md#最后一席的处理顺序) · [两个 HTTP 示例](../api/README.md#两条课堂接口)

### 其他三个模块的易错分支

| 场景 | 判定与结果 |
| --- | --- |
| 求助没有回复但已在线下解决 | 先查解决记录。存在时显示已解决，无记录才根据回复数区分待回应和已有回应。招领另用领取记录，只有发布人确认实物交还后才能写入。 |
| 旧经验先被判失效，随后作者自查 | 自查不能解除已确认的失效。仅晚于最近一次失效确认且仍有效的官方核验可恢复官方标识。原有反馈及依据继续保留。 |
| 两人举报同一内容 | 各有自己的受理编号。内容已隐藏时，同因可关联原处置，异因单独复核并记录自己的结论。证据不足也不恢复原文，不重复隐藏或通知作者。 |

## 3. 用例、数据表与接口对照

[数据库设计](database.md)收录 22 张表和 37 条外键关系。[建表 SQL](schema.sql)给出字段与约束。[OpenAPI](../api/openapi.yaml)定义网页端接口。表中的名称可在契约中按 `operationId` 搜索。每个接口的 `x-use-cases` 指明关联用例。

| 用例 | 主要数据表 | 关键操作 |
| --- | --- | --- |
| [UC-A01 发布招募](../srs.md#fr-a01-发布结伴招募) | student、content、recruitment | `createRecruitment`、`getRecruitment` |
| [UC-A02 筛选招募](../srs.md#fr-a02-筛选结伴招募) | recruitment、application | `searchRecruitments` |
| [UC-A03 提交申请](../srs.md#fr-a03-提交结伴申请) | application、notice、push_outbox | `applyToRecruitment`、`getApplication` |
| [UC-A04 审核申请](../srs.md#fr-a04-审核结伴申请) | recruitment、application、direct_message | `approveApplication`、`getPeerContact`、`sendMessage` |
| [UC-A05 结束招募](../srs.md#fr-a05-结束结伴招募) | recruitment、application | `closeRecruitment`、`listMyApplications` |
| [UC-B01 发布求助](../srs.md#fr-b01-发布校园求助) | content、help_post | `createHelp`、`listHelp` |
| [UC-B02 回应求助](../srs.md#fr-b02-回应校园求助) | content、help_post、help_reply | `replyToHelp` |
| [UC-B03 查看进展](../srs.md#fr-b03-查看求助进展) | help_post、help_reply、help_resolution | `listMyHelp`、`getHelp` |
| [UC-B04 确认解决](../srs.md#fr-b04-确认求助结果) | help_post、help_resolution | `resolveHelp` |
| [UC-B05 招领与交还](../srs.md#fr-b05-发布招领并确认领取) | content、found_post、claim_record | `createFound`、`getFound`、`confirmClaim` |
| [UC-C01 发布经验](../srs.md#fr-c01-发布校园经验) | experience、tag、experience_tag | `publishExperience` |
| [UC-C02 组合检索](../srs.md#fr-c02-检索校园经验) | experience、experience_tag、tag、experience_vote | `searchExperiences` |
| [UC-C03 时效核验](../srs.md#fr-c03-查阅并核验经验时效) | experience、experience_check、feedback_review、role_grant | `getExperience`、`selfCheck`、`officialCheck` |
| [UC-C04 标记有效](../srs.md#fr-c04-标记经验有效) | experience_vote、experience | `markHelpful`、`searchExperiences` |
| [UC-C05 核实反馈](../srs.md#fr-c05-提交并核实失效反馈) | feedback、feedback_review、notice | `submitFeedback`、`reviewFeedback` |
| [UC-D01 提交举报](../srs.md#fr-d01-提交举报并查看结果) | content、report | `createReport`、`listMyReports`、`getMyReport` |
| [UC-D02 处置举报](../srs.md#fr-d02-处置举报并留痕) | role_grant、report、content_action、notice | `reviewQueue`、`getReviewFile`、`closeReport` |

## 4. 非功能需求怎么验收

以下是试点目标。当前只做了[设计与数据库验证](verification.md)，应用性能和权限仍需在实现后测试。

| 需求 | 设计措施 | 验收口径 |
| --- | --- | --- |
| [NFR-D03 高峰检索](../srs.md#nfr-d03-高峰时段稳定检索) | 按标签索引筛选候选集，批量聚合有效标记和时效，分页返回。包含合法空结果。 | 至少 5,000 条模拟经验，预热 1 分钟后 100 QPS 持续 3 分钟。发满 18,000 次，至少 17,100 次在 1.5 秒内成功返回，失败不超过 17 次。另测 30 次首屏，至少 29 次在 2 秒内显示结果或空态。 |
| [NFR-D04 举报隐私](../srs.md#nfr-d04-限制举报资料访问) | 私有查询带举报人条件，处置检查专门授权，作者通知单独定义返回字段。 | 使用举报人、被举报人、无关学生、授权管理员和未登录状态检查列表、详情、结案及通知。越权不泄露测试标记、不改变状态。 |
| [NFR-D05 推送恢复](../srs.md#nfr-d05-推送中断时保留申请通知) | 申请与站内通知同事务提交。后台独立补送，以通知编号去重。 | 外部推送中断 60 秒，站内两个入口 3 秒内各一条。独立探测首次成功后 30 秒内旧通知接收一次。再提交一条新申请，按同样窗口验证新通知且旧通知不重复。 |

## 5. 评审与后续工作

当前提交供课堂评审。评审后在本次 PR 中逐条记录意见、对应修改和复核结果。教师在纸质评审表签字或通过 Issue 留下明确确认后，记录实际评审依据，再由张茗博统一核对并合并。需求分析的签字仅对应上一阶段。

[首轮计划](iteration-plan.md#m1-从第一天到演示)用 8 个工作日跑通发布、申请、审批、联系和结束招募。验收包含重复申请、越权审批、并发最后一席及通知中断恢复。
