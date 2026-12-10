# 校圈需求追溯矩阵 v1

本表对应 [SRS v1.0](srs.md) 与 [校圈用例图](srs-use-cases.svg)。非功能需求映射到应用该约束的用例。模型元素链接指向对应图，链接文字标明具体的类、状态或交互。

| 需求 ID | 用例编号 | 模型元素 |
| --- | --- | --- |
| [FR-A01](srs.md#fr-a01-发布结伴招募) | UC-A01 | [结伴招募.发布](../models/diagrams/class-a.svg)；[初始招募 → 招募中、到期 → 已结束](../models/diagrams/state-a.svg)；[发布交互](../models/diagrams/sequence-a01.svg) |
| [FR-A02](srs.md#fr-a02-筛选结伴招募) | UC-A02 | [结伴招募.按条件筛选](../models/diagrams/class-a.svg)；[筛选与空态](../models/diagrams/sequence-a02.svg) |
| [FR-A03](srs.md#fr-a03-提交结伴申请) | UC-A03 | [结伴申请、联系方式授权](../models/diagrams/class-a.svg)；[提交 → 待审批](../models/diagrams/state-a.svg)；[提交、重复申请、权限分支](../models/diagrams/sequence-a03.svg) |
| [FR-A04](srs.md#fr-a04-审核结伴申请) | UC-A04 | [结伴招募.审批并占用席位](../models/diagrams/class-a.svg)；[招募中 → 已成队、申请失效](../models/diagrams/state-a.svg)；[审批、并发占位和无联系方式时站内联系](../models/diagrams/sequence-a04.svg) |
| [FR-A05](srs.md#fr-a05-结束结伴招募) | UC-A05 | [结伴招募.结束招募](../models/diagrams/class-a.svg)；[招募中或已成队 → 已结束](../models/diagrams/state-a.svg)；[主动结束和越权分支](../models/diagrams/sequence-a05.svg) |
| [FR-B01](srs.md#fr-b01-发布校园求助) | UC-B01 | [求助帖.发布](../models/diagrams/class-b.svg)；[发布 → 待回应](../models/diagrams/state-b.svg)；[发布和必填项校验](../models/diagrams/sequence-b01.svg) |
| [FR-B02](srs.md#fr-b02-回应校园求助) | UC-B02 | [求助回复.回应求助](../models/diagrams/class-b.svg)；[待回应 → 已有回应](../models/diagrams/state-b.svg)；[首条回复](../models/diagrams/sequence-b02.svg) |
| [FR-B03](srs.md#fr-b03-查看求助进展) | UC-B03 | [求助帖.查看本人求助进展](../models/diagrams/class-b.svg)；[三个状态及其优先级](../models/diagrams/state-b.svg)；[查询本人进展](../models/diagrams/sequence-b03.svg) |
| [FR-B04](srs.md#fr-b04-确认求助结果) | UC-B04 | [解决记录.确认解决](../models/diagrams/class-b.svg)；[待回应或已有回应 → 已解决](../models/diagrams/state-b.svg)；[确认和越权分支](../models/diagrams/sequence-b04.svg) |
| [FR-B05](srs.md#fr-b05-发布招领并确认领取) | UC-B05 | [招领帖、领取记录](../models/diagrams/class-b.svg)；[待认领 → 已领取](../models/diagrams/state-b.svg)；[发布、确认交还和越权分支](../models/diagrams/sequence-b05.svg) |
| [FR-C01](srs.md#fr-c01-发布校园经验) | UC-C01 | [经验帖.发布、分类标签](../models/diagrams/class-c.svg)；[结构化发布](../models/diagrams/sequence-c01.svg) |
| [FR-C02](srs.md#fr-c02-检索校园经验) | UC-C02 | [检索条件、经验帖、分类标签](../models/diagrams/class-c.svg)；[组合检索和合法空结果](../models/diagrams/sequence-c02.svg) |
| [FR-C03](srs.md#fr-c03-查阅并核验经验时效) | UC-C03 | [经验帖.计算时效提示、时效核验记录](../models/diagrams/class-c.svg)；[时效展示规则](../models/diagrams/state-c.svg)；[查阅、作者自查、官方核验](../models/diagrams/sequence-c03.svg) |
| [FR-C04](srs.md#fr-c04-标记经验有效) | UC-C04 | [有效标记、经验帖.计算亲测有效数](../models/diagrams/class-c.svg)；[首次标记、重复标记与排序](../models/diagrams/sequence-c04.svg) |
| [FR-C05](srs.md#fr-c05-提交并核实失效反馈) | UC-C05 | [失效反馈、反馈处理记录](../models/diagrams/class-c.svg)；[待核实 → 已确认失效或未能核实](../models/diagrams/state-c.svg)；[提交反馈和核实分支](../models/diagrams/sequence-c05.svg) |
| [FR-D01](srs.md#fr-d01-提交举报并查看结果) | UC-D01 | [举报.提交或返回已有编号、查看处理结果](../models/diagrams/class-d.svg)；[待处理与已结案](../models/diagrams/state-d.svg)；[受理、重复提交及结案后查询](../models/diagrams/sequence-d01.svg) |
| [FR-D02](srs.md#fr-d02-处置举报并留痕) | UC-D02 | [授权管理员、结案记录、内容处置](../models/diagrams/class-d.svg)；[内容隐藏和举报结案](../models/diagrams/state-d.svg)；[同因关联、异因复核及理由检查](../models/diagrams/sequence-d02.svg) |
| [NFR-D03](srs.md#nfr-d03-高峰时段稳定检索) | UC-C02 | [检索条件、经验帖](../models/diagrams/class-c.svg)；[组合检索和 NFR-D03 峰值验收](../models/diagrams/sequence-c02.svg) |
| [NFR-D04](srs.md#nfr-d04-限制举报资料访问) | UC-D01、UC-D02 | [举报、授权管理员、结案记录](../models/diagrams/class-d.svg)；[越权不改变状态](../models/diagrams/state-d.svg)；[举报人读取本人结案结果](../models/diagrams/sequence-d01.svg)；[越权读取、处置及作者通知](../models/diagrams/sequence-d02.svg) |
| [NFR-D05](srs.md#nfr-d05-推送中断时保留申请通知) | UC-A03、UC-A04 | [结伴申请、站内申请通知](../models/diagrams/class-a.svg)；[中断、站内可见、恢复与去重交付](../models/diagrams/sequence-notification.svg) |
