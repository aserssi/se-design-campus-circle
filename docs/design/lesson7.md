# 校圈 · 详细设计与迭代计划

校圈面向同校学生，提供结伴招募、校园互助、经验分享和社区管理。今天以**校园打印求助**为例，看看系统如何区分“有人回应”和“问题已解决”。

## 一、概要设计规约完成情况

**第六课的[概要设计规约 v1.0](README.md) 已完成，教师已签字，无修改意见。** 评审稿经 [PR #39](https://github.com/aserssi/se-design-campus-circle/pull/39) 合入主分支，[PR #40](https://github.com/aserssi/se-design-campus-circle/pull/40) 记录了定稿结论。

| 设计成果 | 设计内容 | 在校园互助中的作用 |
| --- | --- | --- |
| [系统架构](README.md#1-系统边界与架构) | Vue 3 展示页面，Spring Boot 分层处理请求，MySQL 保存业务数据。 | 页面提交解决说明，服务端校验操作者身份，数据库保存确认结果。 |
| [数据库设计](database.md#b-校园互助和招领) | 22 张表、37 条外键关系。求助、回复和解决记录分别存储。 | 一条求助可以有多条回复，也可以没有回复。每条求助最多有一条解决记录。 |
| [接口契约](../api/README.md#网页端接口索引) | OpenAPI 定义 37 个操作，约定输入、输出、权限及错误码。 | “我的求助”和帖子详情采用同一套进度规则，只有发起人可以确认解决。 |

**设计取舍**　将回复和解决记录分开保存，既能保留同学的帮助过程，也允许发起人在线下解决后直接确认。

## 二、详细设计与迭代计划

### 详细设计 · 求助帖没有回复，能否显示“已解决”？

**[查看 B 模块详细设计 · 校园互助与招领](components.md#b校园互助与招领)**　　[数据表关系](database.md#b-校园互助和招领) · [验收用例](test-plan.md#m2互助招领和举报)

**场景**　小林发帖请同学帮忙打印一份报告。帖子还没有回复，室友已经把纸质报告交给了他。小林填写“室友已帮忙打印并交给我”，点击“确认解决”。此时列表应该显示 **已解决 · 0 条回复**。

**谁能确认？** 互助服务 `HelpService` 从登录凭证取得当前学生身份，根据求助编号查找发起人。本人提交非空说明后，系统保存说明和确认时间。其他学生代为确认会收到 `403`，重复确认会收到 `409`，原记录不变。

**怎样判断进度？** 查询服务 `HelpQuery` 先检查是否有解决记录，再判断回复数。列表和详情共用以下规则。

| 有解决记录吗？ | 回复数 | 页面状态 | 典型情况 |
| --- | --- | --- | --- |
| 没有 | 0 | 待回应 | 刚发布打印求助 |
| 没有 | 至少 1 条 | 已有回应 | 同学说可以帮忙，报告还没交到手中 |
| 有 | 0 或更多 | **已解决** | 小林确认已收到报告，包括线下交付的情况 |

**边界情况**　如果一条回复和确认解决几乎同时到达，回复照常计数，状态仍为“已解决”。详情保留解决说明和确认时间。

本案例属于 **M2 设计方案**，对应 [#7 查看求助进展](https://github.com/aserssi/se-design-campus-circle/issues/7) 与 [#8 确认求助结果](https://github.com/aserssi/se-design-campus-circle/issues/8)。

### 迭代计划 · 每轮交付什么？

20 条用户故事已关联到 3 个 GitHub 里程碑，每轮预计 **8 个工作日**。第一轮先跑通结伴流程，之后复用身份校验、内容编号和通知机制。

| 里程碑 | 用户能完成的操作 | 关键验收标准 |
| --- | --- | --- |
| [M1 结伴与通知](https://github.com/aserssi/se-design-campus-circle/milestone/1) · 6 条 | 发布招募、筛选、申请、审批、站内联系和结束招募。 | 两端人数一致，最后一席只有一人获准。外部推送中断时站内申请仍可查，恢复后只补送一次。 |
| [M2 互助、招领与举报](https://github.com/aserssi/se-design-campus-circle/milestone/2) · 8 条 | 回应求助、确认解决、登记失物交还、举报并查看处置结果。 | 只有发布人能确认解决或领取。举报人可查自己的结果，被举报人看不到举报人的私密材料。 |
| [M3 经验检索与纠错](https://github.com/aserssi/se-design-campus-circle/milestone/3) · 6 条 | 发布和筛选经验，标记有效，提交纠错并查看核验结果。 | 失效经验有明确提示。用 5,000 条模拟数据验证高峰检索，在每秒 100 次请求下，至少 95% 的请求在 1.5 秒内成功返回。 |

**第一轮已经验证了什么？** 双会话自动测试模拟甲发布三人招募、乙按校区筛选并申请。甲批准后，两个页面刷新都从 1/3 变为 2/3。另一次并发测试从 2/3 开始，验证了最终只有一人获得最后一席。

**第一轮还要验收什么？** 完成授权联系、站内消息和主动结束招募，再模拟推送中断与恢复。王君逸负责招募和并发用例，元梓浩执行多账号页面测试，丁子峻负责通知故障用例，张茗博复测并统一验收。

[双会话实测画面](lesson7-talk.md#评审追问) · [迭代计划](iteration-plan.md) · [测试分工与标准](test-plan.md#测试分工) · [自动测试记录](https://github.com/aserssi/se-design-campus-circle/actions/runs/51735753365)

## 三、正式运行环境部署图

**部署方案（规划）**　学生通过校园网或互联网访问校圈。首期计划使用一台云服务器，统一部署 Nginx、Vue 3 静态文件、Spring Boot 和 MySQL。外部推送按需接入。

```mermaid
flowchart LR
    subgraph clients["学生端"]
        phone["手机浏览器"]
        pc["电脑浏览器"]
    end
    subgraph cloud["云服务器（规划）"]
        gateway["Nginx<br/>反向代理"]
        subgraph boot["Spring Boot · Java 21"]
            api["业务接口<br/>身份校验与审批"]
            worker["后台通知任务<br/>按编号重试"]
        end
        assets["Vue 3 静态文件<br/>HTML · JS · CSS"]
        db[("MySQL 8.4<br/>业务数据与通知")]
    end
    provider["外部推送服务<br/>可选接入"]
    phone -->|"HTTPS 443"| gateway
    pc -->|"HTTPS 443"| gateway
    gateway -->|"读取文件"| assets
    gateway -->|"/api/v1 · 8080"| api
    api -->|"JDBC 3306"| db
    worker -->|"任务与回执"| db
    worker -.->|"HTTPS 443"| provider
    classDef user fill:#e4f5ef,stroke:#34826d,color:#164938
    classDef service fill:#e0effc,stroke:#3978a5,color:#103c5c
    classDef store fill:#fff1d6,stroke:#aa7632,color:#573909
    class phone,pc,assets user
    class gateway,api,worker service
    class db,provider store
    style clients fill:#f3faf7,stroke:#8ab9a8,color:#164938
    style cloud fill:#f4f8fb,stroke:#7b9cb2,color:#153b59
    style boot fill:#ffffff,stroke:#85abc3,color:#153b59
    linkStyle default stroke:#41647a,fill:none
```

[查看高清原图](diagrams/deployment.png) · [部署说明](deployment.md)

1. **进入校圈。** 手机或电脑浏览器通过 HTTPS 访问 Nginx 的 443 端口。Nginx 返回 Vue 3 页面，并把 `/api/v1` 下的业务请求转发给 Spring Boot。
2. **确认求助结果。** 小林提交说明后，Spring Boot 核实发起人身份，通过 MySQL 保存解决记录。列表与详情再次查询时都显示“已解决”。应用的 8080 端口和数据库的 3306 端口仅在服务器内部使用。
3. **外部通知按需接入。** 图中的虚线用于结伴申请等可选推送。求助状态直接依据数据库记录判断，外部推送中断不会妨碍小林确认解决。
