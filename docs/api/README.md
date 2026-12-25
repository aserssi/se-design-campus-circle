# 校圈接口契约

**概要设计 v1.0**　[完整 OpenAPI 3.0.3](openapi.yaml) · [概要设计](../design/README.md) · [数据库设计](../design/database.md)

## 网页、内部模块与外部系统

| 使用方 | 调用方式 | 输入、输出与失败处理 |
| --- | --- | --- |
| 学生、版主及管理员的 Vue 3 页面 | HTTPS，统一前缀 `/api/v1` | 发送登录凭证、资源编号、查询条件或 JSON 正文。成功返回当前角色可读的对象。失败响应只含 `code`、`message` 和 `traceId`。 |
| 进程内业务模块 | 直接调用应用接口 | 传递可信登录身份、目标编号及业务参数。返回领域结果或可识别的失败原因，不对网页开放内部方法。 |
| 外部推送服务 | 通知适配器发起 HTTPS 请求 | 只传投递编号、接收方令牌及消息类型。成功以接收回执为准。超时和暂时不可用进入补送，不能阻塞站内申请。 |

[OpenAPI 规范](https://spec.openapis.org/oas/v3.0.3.html)中的 `paths` 在本项目只描述网页可调用的服务端接口。可将本目录的 YAML 文件导入支持 OpenAPI 3.0 的阅读工具。示例均使用模拟数据，未部署真实服务。

## 两条课堂接口

### 1. 学生提交结伴申请

**POST** `/api/v1/recruitments/{recruitmentId}/applications`　对应 UC-A03。

路径中的 `recruitmentId` 取 42。登录人从 `Authorization: Bearer <登录凭证>` 解析。`note` 为可选附言，最多 300 字。`shareContact` 为必填布尔值，`contact` 可选。未授权时不保存联系方式，留空也可以申请。

```json
{
  "note": "周三下午可以参加",
  "shareContact": false
}
```

成功返回 **201 Created**。申请和站内通知同时生效，申请仍待审批。

```json
{
  "applicationId": 301,
  "recruitmentId": 42,
  "status": "PENDING"
}
```

重复提交返回 `409 DUPLICATE_APPLICATION`，不增加申请和通知。发起者申请自己的招募返回 `403 FORBIDDEN`。对已满、已主动结束或已到期的招募分别返回 `409 TEAM_FULL`、`409 RECRUITMENT_ENDED`、`409 RECRUITMENT_EXPIRED`。

### 2. 发起者批准一条申请

**POST** `/api/v1/recruitments/{recruitmentId}/applications/{applicationId}/approval`　对应 UC-A04。

发起者用自己的登录凭证提交。路径中的编号为 42 和 301，无请求体，不允许调用方指定审批人或当前人数。应用核对发起者与申请归属，再按[事务顺序](../design/database.md#最后一席的事务顺序)处理。

若 301 先取得最后一席，返回 **200 OK**。

```json
{
  "applicationId": 301,
  "status": "APPROVED",
  "memberCount": 3,
  "capacity": 3,
  "recruitmentStatus": "FULL"
}
```

同一时刻审批 302 的请求在取得锁后发现已满，返回 **409 Conflict**。

```json
{
  "code": "TEAM_FULL",
  "message": "名额已满",
  "traceId": "demo-002"
}
```

若 302 先获批，结果对调。重复批准同一条已获准申请返回 `409 ALREADY_APPROVED`，不再次计数。非发起者返回 `403 FORBIDDEN`。申请编号不属于路径中的招募时返回 `404 NOT_FOUND`。主动结束和自动到期的错误码沿用第一条接口。

### 共同规则

- 所有接口都要求登录，身份验证失败返回 `401 UNAUTHENTICATED`。角色或归属不符返回 `403 FORBIDDEN`。请求参数缺失、非法或包含未声明的正文字段时返回 `400 INVALID_REQUEST`。不可见的公开正文按 `404 NOT_FOUND` 处理。内部故障返回 `500 INTERNAL_ERROR`，避免返回堆栈或原始请求。
- ID 为正整数，时间使用带时区的时间戳。可选字段缺失时省略。联系方式为空时省略 `contact`。请求带 `shareContact: false` 时丢弃联系方式。接口拒绝以请求体冒充申请人、管理员或举报者。
- 有权限查看申请附言的发起者，在批准前也拿不到联系方式。`getPeerContact` 仅向已获批的双方返回对方已授权且填写的值。`getRecruitment` 和 `searchRecruitments` 永远没有附言和联系方式。
- 本人举报、管理员核查及作者通知分别使用 `MyReport`、`ReviewFile`、`ActionNotice`。作者仅能收到 `contentId`、`result` 和 `publicReason`。审核人员填写的公开理由不得包含举报者身份、私密说明或原始举报材料。

### 返回状态与字段一致性

| 返回对象 | 字段约束 |
| --- | --- |
| `Recruitment`、`Application` | 开放招募必须有空位，已满招募剩余为零。结束记录包含原因和时间。待审批申请省略 `decidedAt`，处理后的申请给出决定时间。 |
| `HelpProgress` | 没有回复时省略 `lastReplyAt`，有回复时必须提供。已解决的求助允许零回复。 |
| `Feedback`、`ExperienceDetail` | 待核实反馈没有结论。核实结果须与状态一致。自查与官方核验的类型分别匹配详情标识。 |
| `VoteResult`、`ExperienceCard`、`ExperienceDetail` | 亲测有效数达到 10 才展示精选，所有入口使用同一规则。 |
| `ReportResult` | 隐藏、保留、同因关联须返回对应处置编号。异因独立复核只给出本次结论，不复用原处置编号。 |

以上规则写入 [OpenAPI](openapi.yaml) 的响应模型，见[可复现的校验步骤](../design/verification.md#契约与追溯)。需要读取数据库才能判断的规则，如人数与容量的大小关系、当前账号能否访问某条记录，留给服务端和集成测试检查。

## 模块内部调用

| 应用接口 | 传入 | 成功结果 | 失败时 |
| --- | --- | --- | --- |
| `RecruitmentService.approve` | 当前身份、招募编号、申请编号 | 审批结果、人数及招募状态 | 返回越权、目标不匹配或具体冲突原因。失败不得多占名额。 |
| `ContentPolicy.canRead` | 当前身份、内容编号、读取用途 | 普通可见、授权核查或拒绝 | 普通读取不可见内容时过滤正文。核查另行检查授权。 |
| `FreshnessService.evaluate` | 经验编号、判定时刻、核验与反馈记录 | 当前提示、可展示的依据和有效期 | 未提供官方凭据时拒绝新增官方核验。无有效记录时按分类和发布时间判定。 |
| `NoticeService.enqueue` | 申请、反馈或首次隐藏处置三种来源之一 | 站内通知编号和可选的推送任务 | 来源重复时复用原通知，其他写入失败回滚同一业务事务。 |
| `ModerationService.close` | 操作人、举报编号、结论、公开理由 | 当前举报结论与可选的处置编号 | 未授权、理由为空、已结案或处置方式与内容状态不匹配时拒绝写入。 |

## 外部推送适配器

供应商尚未确定。开启外部推送后，接收令牌由适配器按接收人身份解析，不向网页暴露。以下是校圈要求适配器满足的约定，具体域名、认证方式和令牌来源在接入时核实。

| 操作 | 请求 | 正常返回 | 失败处理 |
| --- | --- | --- | --- |
| `send` | `noticeId`、`recipientToken`、`type=APPLICATION`，用通知编号作幂等键 | `noticeId`、`acceptedAt`。重复请求确认同一次接收。 | 超时、限流或暂时不可用时保留任务，按 1、2、4 秒退避，之后每 4 秒重试。凭证或参数无效时保留任务并告警。 |
| `probe` | 独立的测试探测编号，不使用业务通知 | 探测编号及接收时间。首次成功接收定义为恢复时刻。 | 探测失败时继续保留待投递通知，不能把探测计为业务消息。 |

后台任务只扫描已提交的通知，短事务领取一批到期任务并更新下次尝试时间，释放数据库锁后才访问外部服务。回执编号匹配后写入 `accepted_at`。若对方已接收但回执丢失，继续使用原编号。外部服务必须支持幂等接收，才能满足同一编号只接收一次的目标。恢复时优先补送积压通知，以测试服务接收日志验收，不以手机弹窗或已读时间计。

## 网页端接口索引

下表的路径均省略 `/api/v1`。完整请求体、字段限制、各状态码和响应结构见 [openapi.yaml](openapi.yaml)。


### A 结伴招募

| 功能 | 方法与路径 | operationId |
| --- | --- | --- |
| 发布结伴招募 | `POST /recruitments` | `createRecruitment` |
| 组合筛选招募 | `GET /recruitments` | `searchRecruitments` |
| 查看招募详情 | `GET /recruitments/{recruitmentId}` | `getRecruitment` |
| 提交结伴申请 | `POST /recruitments/{recruitmentId}/applications` | `applyToRecruitment` |
| 查看招募的申请队列 | `GET /recruitments/{recruitmentId}/applications` | `listApplications` |
| 查询本人申请 | `GET /me/applications` | `listMyApplications` |
| 读取单条私有申请 | `GET /applications/{applicationId}` | `getApplication` |
| 批准一条申请 | `POST /recruitments/{recruitmentId}/applications/{applicationId}/approval` | `approveApplication` |
| 读取对方授权信息 | `GET /applications/{applicationId}/contact` | `getPeerContact` |
| 发送站内消息 | `POST /applications/{applicationId}/messages` | `sendMessage` |
| 查看站内会话 | `GET /applications/{applicationId}/messages` | `listMessages` |
| 主动结束招募 | `POST /recruitments/{recruitmentId}/closure` | `closeRecruitment` |

### B 互助与招领

| 功能 | 方法与路径 | operationId |
| --- | --- | --- |
| 发布求助 | `POST /help-posts` | `createHelp` |
| 浏览公开求助 | `GET /help-posts` | `listHelp` |
| 查看求助详情与进展 | `GET /help-posts/{postId}` | `getHelp` |
| 回应或在原帖补充 | `POST /help-posts/{postId}/replies` | `replyToHelp` |
| 查看本人求助进展 | `GET /me/help-posts` | `listMyHelp` |
| 确认求助解决 | `POST /help-posts/{postId}/resolution` | `resolveHelp` |
| 发布招领 | `POST /found-posts` | `createFound` |
| 浏览招领列表 | `GET /found-posts` | `listFound` |
| 查看招领详情 | `GET /found-posts/{postId}` | `getFound` |
| 确认已交还 | `POST /found-posts/{postId}/claim` | `confirmClaim` |

### C 经验与核验

| 功能 | 方法与路径 | operationId |
| --- | --- | --- |
| 发布结构化经验 | `POST /experiences` | `publishExperience` |
| 组合检索经验 | `GET /experiences` | `searchExperiences` |
| 展示经验与当前时效 | `GET /experiences/{experienceId}` | `getExperience` |
| 原作者自查 | `POST /experiences/{experienceId}/self-checks` | `selfCheck` |
| 官方核验 | `POST /experiences/{experienceId}/official-checks` | `officialCheck` |
| 标记亲测有效 | `POST /experiences/{experienceId}/votes` | `markHelpful` |
| 提交失效反馈 | `POST /experiences/{experienceId}/feedback` | `submitFeedback` |
| 核实反馈 | `POST /feedback/{feedbackId}/review` | `reviewFeedback` |

### D 举报与处置

| 功能 | 方法与路径 | operationId |
| --- | --- | --- |
| 私下举报可见内容 | `POST /reports` | `createReport` |
| 查看我的举报 | `GET /me/reports` | `listMyReports` |
| 按本人受理编号查看结果 | `GET /me/reports/{reportId}` | `getMyReport` |
| 待处理举报队列 | `GET /moderation/reports` | `reviewQueue` |
| 核对举报及原内容 | `GET /moderation/reports/{reportId}` | `getReviewFile` |
| 逐条结案 | `POST /moderation/reports/{reportId}/closure` | `closeReport` |

### 站内通知

| 功能 | 方法与路径 | operationId |
| --- | --- | --- |
| 查看本人站内通知 | `GET /me/notices` | `listNotices` |
