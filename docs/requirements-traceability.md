# 校圈需求追溯矩阵 v1

[需求分析规约 v1.0](requirements-analysis.md) · [SRS v1.0](srs.md) · [用例图](srs-use-cases.svg) · [模型源文件与预览](../models/README.md)

点击需求编号查看验收标准与调研依据，点击用例查看顺序图。第三列列出所涉及的类和状态变化。非功能需求沿用受约束的用例，通知故障与恢复另有一张顺序图。

| 需求 ID | 用例与顺序图 | 模型元素 |
| --- | --- | --- |
| [FR-A01](srs.md#fr-a01-发布结伴招募) | [UC-A01 发布结伴招募](../models/diagrams/sequence-a01.svg) | [学生、结伴招募、结伴申请](../models/diagrams/class-a.svg) · [发布后招募中，到期后已结束](../models/diagrams/state-a.svg) |
| [FR-A02](srs.md#fr-a02-筛选结伴招募) | [UC-A02 筛选结伴招募](../models/diagrams/sequence-a02.svg) | [结伴招募](../models/diagrams/class-a.svg) · 过滤已满、到期及不匹配的招募 |
| [FR-A03](srs.md#fr-a03-提交结伴申请) | [UC-A03 提交结伴申请](../models/diagrams/sequence-a03.svg) | [学生、结伴招募、结伴申请、联系方式授权、站内申请通知](../models/diagrams/class-a.svg) · [提交 → 待审批](../models/diagrams/state-a.svg) · 重复提交不新增通知 |
| [FR-A04](srs.md#fr-a04-审核结伴申请) | [UC-A04 审核结伴申请](../models/diagrams/sequence-a04.svg) | [结伴招募、结伴申请、联系方式授权](../models/diagrams/class-a.svg) · [满员成队，其余申请失效](../models/diagrams/state-a.svg) |
| [FR-A05](srs.md#fr-a05-结束结伴招募) | [UC-A05 结束结伴招募](../models/diagrams/sequence-a05.svg) | [结伴招募、结伴申请](../models/diagrams/class-a.svg) · [招募中或已成队 → 已结束](../models/diagrams/state-a.svg) |
| [FR-B01](srs.md#fr-b01-发布校园求助) | [UC-B01 发布校园求助](../models/diagrams/sequence-b01.svg) | [学生、求助帖](../models/diagrams/class-b.svg) · [发布 → 待回应](../models/diagrams/state-b.svg) |
| [FR-B02](srs.md#fr-b02-回应校园求助) | [UC-B02 回应校园求助](../models/diagrams/sequence-b02.svg) | [学生、求助帖、求助回复](../models/diagrams/class-b.svg) · [待回应 → 已有回应](../models/diagrams/state-b.svg) |
| [FR-B03](srs.md#fr-b03-查看求助进展) | [UC-B03 查看求助进展](../models/diagrams/sequence-b03.svg) | [求助帖、求助回复、解决记录](../models/diagrams/class-b.svg) · [已解决优先于回复数](../models/diagrams/state-b.svg) |
| [FR-B04](srs.md#fr-b04-确认求助结果) | [UC-B04 确认求助结果](../models/diagrams/sequence-b04.svg) | [学生、求助帖、解决记录](../models/diagrams/class-b.svg) · [待回应或已有回应 → 已解决](../models/diagrams/state-b.svg) |
| [FR-B05](srs.md#fr-b05-发布招领并确认领取) | [UC-B05 发布招领并确认领取](../models/diagrams/sequence-b05.svg) | [学生、招领帖、领取记录](../models/diagrams/class-b.svg) · [待认领 → 已领取](../models/diagrams/state-b.svg) |
| [FR-C01](srs.md#fr-c01-发布校园经验) | [UC-C01 发布校园经验](../models/diagrams/sequence-c01.svg) | [学生、经验帖、分类标签](../models/diagrams/class-c.svg) |
| [FR-C02](srs.md#fr-c02-检索校园经验) | [UC-C02 检索校园经验](../models/diagrams/sequence-c02.svg) | [学生、经验帖、分类标签、检索条件](../models/diagrams/class-c.svg) |
| [FR-C03](srs.md#fr-c03-查阅并核验经验时效) | [UC-C03 查阅并核验经验时效](../models/diagrams/sequence-c03.svg) | [学生、授权版主、经验帖、时效核验记录、反馈处理记录](../models/diagrams/class-c.svg) · [确认失效、官方核验与到期重判](../models/diagrams/state-c.svg) |
| [FR-C04](srs.md#fr-c04-标记经验有效) | [UC-C04 标记经验有效](../models/diagrams/sequence-c04.svg) | [学生、经验帖、检索条件、有效标记](../models/diagrams/class-c.svg) · 每人每帖只计一次，按有效数排序 |
| [FR-C05](srs.md#fr-c05-提交并核实失效反馈) | [UC-C05 提交并核实失效反馈](../models/diagrams/sequence-c05.svg) | [学生、授权版主、经验帖、失效反馈、反馈处理记录](../models/diagrams/class-c.svg) · [待核实 → 已确认失效或未能核实](../models/diagrams/state-c.svg) · 保留反馈处理依据 |
| [FR-D01](srs.md#fr-d01-提交举报并查看结果) | [UC-D01 提交举报并查看结果](../models/diagrams/sequence-d01.svg) | [学生、可举报内容、举报、结案记录](../models/diagrams/class-d.svg) · [待处理与已结案](../models/diagrams/state-d.svg) |
| [FR-D02](srs.md#fr-d02-处置举报并留痕) | [UC-D02 处置举报并留痕](../models/diagrams/sequence-d02.svg) | [授权管理员、可举报内容、举报、结案记录、内容处置](../models/diagrams/class-d.svg) · [内容隐藏和举报结案](../models/diagrams/state-d.svg) · 同因关联，异因独立复核 |
| [NFR-D03](srs.md#nfr-d03-高峰时段稳定检索) | [UC-C02 检索校园经验](../models/diagrams/sequence-c02.svg) | [经验帖、检索条件](../models/diagrams/class-c.svg) · 高峰检索、合法空结果与首屏时限 |
| [NFR-D04](srs.md#nfr-d04-限制举报资料访问) | [UC-D01 提交举报并查看结果](../models/diagrams/sequence-d01.svg)、[UC-D02 处置举报并留痕](../models/diagrams/sequence-d02.svg) | [学生、授权管理员、举报、结案记录](../models/diagrams/class-d.svg) · [越权不改变状态](../models/diagrams/state-d.svg) |
| [NFR-D05](srs.md#nfr-d05-推送中断时保留申请通知) | [UC-A03 提交结伴申请](../models/diagrams/sequence-a03.svg)、[UC-A04 审核结伴申请](../models/diagrams/sequence-a04.svg) | [结伴申请、站内申请通知](../models/diagrams/class-a.svg) · [中断、站内可见、恢复与去重补送](../models/diagrams/sequence-notification.svg) |
