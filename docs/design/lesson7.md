# 校圈 · 详细设计与迭代计划

校圈面向同校学生，提供结伴招募、校园互助、经验分享和社区管理。下面以**三人自习组的最后一个名额**为例，说明一次审批从页面点击到数据库提交的全过程。

## 一、概要设计规约完成情况

**第六课的[概要设计规约 v1.0](README.md) 已完成，教师已签字，无修改意见。** 评审稿经 [PR #39](https://github.com/aserssi/se-design-campus-circle/pull/39) 合入主分支，[PR #40](https://github.com/aserssi/se-design-campus-circle/pull/40) 记录了定稿结论。

| 设计成果 | 已确定的方案 | 对结伴审批的作用 |
| --- | --- | --- |
| [系统架构](README.md#1-系统边界与架构) | Vue 3 提供交互页面，Spring Boot 按接口、业务、数据访问分层，四个业务模块统一部署。 | 页面提交审批请求，业务层判断权限和名额，数据访问层负责读写。 |
| [数据库设计](database.md) | 22 张表、37 条外键关系。学生、招募和申请三张表描述谁发起、谁申请、申请属于哪次招募。 | 同一学生对同一招募只能申请一次。人数由发起者与已获批的申请计算。 |
| [接口契约](../api/README.md) | OpenAPI 定义 37 个操作，约定请求字段、响应结构、权限和错误码。 | 页面能区分审批成功、没有权限和名额已满，并给出相应提示。 |

两项架构决策说明了[为什么采用分层单体](../adr/0001-layered-monolith.md)，以及[为什么同一招募的审批要依次处理](../adr/0002-last-seat.md)。

## 二、详细设计与迭代计划

### 详细设计 · 两份申请如何竞争最后一席？

甲发起三人自习组，乙已获准加入，当前人数为 **2/3**。丙、丁分别提交申请 301 和 302。甲在两个页面上几乎同时点击“同意入队”，两边都显示还有一个名额。

**审批服务负责核实发起者身份，并保证获准人数不超过容量。** 它从登录凭证中取得操作人身份，从请求路径中取得招募编号和申请编号。页面不能自行指定审批人或剩余人数。

两份申请是两条不同的记录，却共用同一个名额。若只锁各自的申请，两个请求都可能读到 2/3。因此，服务先锁定同一条招募记录，再核对申请并计算人数。

| 处理步骤 | 申请 301 先取得招募锁 | 申请 302 随后取得招募锁 |
| --- | --- | --- |
| 核对条件 | 确认甲是发起者，申请属于本组、仍待审批，招募未到期且还剩一席。 | 等待前一次审批提交。取得锁后，重新读取招募和申请状态。 |
| 更新状态 | 批准 301，把其余待审申请标为满员失效，两项变更在同一事务中提交。 | 读到 302 已因满员失效，保留现有名单，不再增加人数。 |
| 返回结果 | `200 APPROVED`，丙已入队。 | `409 TEAM_FULL`，丁看到“名额已满”。 |

**验收结果是全组恰好 3 人。** 如果 302 先取得锁，获准者随之改变。无关学生代为审批会收到 `403`，名单不变。等待期间若招募到期，服务会关闭仍在等待的申请并提示到期。

[详细设计规约](components.md) · [并发审批时序图](components.md#最后一席的处理顺序) · [数据库事务顺序](database.md#最后一席的事务顺序)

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
2. **审批入队。** 发起者点击“同意入队”，Spring Boot 核实身份，通过 MySQL 事务处理最后一席。提交后，两个页面重新查询都能看到 3/3。应用的 8080 端口和数据库的 3306 端口只在服务器内部使用。
3. **发送通知。** 学生提交申请时，系统同时保存申请与站内通知。若已开启外部推送，后台任务在事务提交后投递。推送服务暂时不可用时，发起者仍能在校圈查看申请。
