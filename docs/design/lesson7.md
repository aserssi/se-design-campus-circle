# 校圈 · 第 7 课课堂汇报

**5 分钟**　概要设计完成情况 1 分钟 · 详细设计与迭代计划 3 分钟 · 部署图 1 分钟

[主讲稿](lesson7-talk.md) · [实测画面与答疑](lesson7-talk.md#评审追问) · [GitHub 里程碑](https://github.com/aserssi/se-design-campus-circle/milestones)

## 0:00–1:00　上节课的设计规约完成了吗？

**已完成。** [概要设计规约 v1.0](README.md) 已获教师签字，无修改意见。评审稿由 [PR #39](https://github.com/aserssi/se-design-campus-circle/pull/39) 合入主分支，定稿记录见 [PR #40](https://github.com/aserssi/se-design-campus-circle/pull/40)。

| 上节课交付 | 仓库中的成果 |
| --- | --- |
| 系统架构 | [架构图](diagrams/architecture.svg)与两份决策记录说明[分层单体选型](../adr/0001-layered-monolith.md)和[并发审批方案](../adr/0002-last-seat.md)。 |
| 数据库 | [ER 图与建表脚本](database.md)覆盖 22 张表、37 条外键关系。 |
| 接口契约 | [OpenAPI](../api/README.md) 定义 37 个接口操作，明确输入、输出、权限和错误码。 |

## 1:00–4:00　详细设计与迭代计划

### 1:00–2:30　最后一个名额，如何避免两人同时入队？

三人自习组已有两人。发起者同时同意申请 301 和 302。审批服务根据登录身份、招募编号和申请编号，判断谁可以入队，并返回申请结果和最新人数。

| 处理阶段 | 申请 301 先取得锁 | 申请 302 随后取得锁 |
| --- | --- | --- |
| 检查 | 锁定同一条招募，核对发起者、申请归属、截止时间和人数。 | 等待招募解锁，取得锁后重新读取状态。 |
| 写入 | 批准 301，同时将其余待审申请标为满员失效，一次提交。 | 发现最后一席已被占用，人数保持不变。 |
| 结果 | **已入队，3/3** · 200 | **名额已满，3/3** · 409 |

先取得锁的申请先处理。两次请求的顺序互换，最终仍只新增一人。[详细设计规约](components.md) · [并发时序图](components.md#最后一席的处理顺序)

### 2:30–4:00　三轮迭代如何验收？

20 条用户故事已分配到 3 个 GitHub 里程碑，**每轮预计 8 个工作日**。

| 里程碑 | 故事数 | 到期时展示什么 |
| --- | --- | --- |
| [M1 结伴与通知](https://github.com/aserssi/se-design-campus-circle/milestone/1) | 6 | 发布、筛选、申请、审批、联系到结束。最后一席不超员，推送恢复后只补送一次。 |
| [M2 互助与招领](https://github.com/aserssi/se-design-campus-circle/milestone/2) | 8 | 确认求助解决和失物交还。举报结案后，各身份只能看到获准查看的信息。 |
| [M3 经验与检索](https://github.com/aserssi/se-design-campus-circle/milestone/3) | 6 | 发布、查找、纠错和重新核验经验，展示高峰检索测试结果。 |

**当前进度**　甲发布三人招募，乙申请，甲批准。两端刷新后都从 1/3 变成 2/3。最后一席的并发测试已通过。联系、主动结束和推送恢复仍是第一轮验收目标。

[迭代日程](iteration-plan.md) · [两端实测画面](lesson7-talk.md#评审追问) · [主分支测试记录](https://github.com/aserssi/se-design-campus-circle/actions/runs/51735753365)

## 4:00–5:00　部署图

**课堂演示只用一台笔记本。** 浏览器、应用服务和数据库都在本机运行。

![部署图，浏览器通过本机 8080 端口访问 Spring Boot，应用通过 JDBC 连接 MySQL 3306 端口](diagrams/deployment.svg)

1. 浏览器展示 Vue 3 页面。发起者点击“同意入队”，页面向本机 8080 端口发送请求。
2. Spring Boot 核实身份和名额，通过 JDBC 访问本机 3306 端口的 MySQL。
3. 数据库提交事务后，应用返回结果。两个浏览器会话刷新后看到相同人数。

[部署说明与图源](deployment.md) · [本机启动步骤](../../RUN.md)
