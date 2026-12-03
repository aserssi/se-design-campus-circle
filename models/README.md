# 校圈分析模型

模型依据 [SRS v1.0](../docs/srs.md) 的 17 个用例和 3 项非功能需求。按模块阅读渲染图，或打开 PlantUML 源文件用于课堂互查。[追溯矩阵](../docs/requirements-traceability.md)可按需求编号定位到具体类、状态和交互。

| 模块 | 类图 | 状态图 | 顺序图 |
| --- | --- | --- | --- |
| A 结伴招募 | [类图](diagrams/class-a.svg) | [招募及申请](diagrams/state-a.svg) | [招募、申请与审批](diagrams/sequence-a.svg) · [通知故障与恢复](diagrams/sequence-notification.svg) |
| B 互助与招领 | [类图](diagrams/class-b.svg) | [求助和招领](diagrams/state-b.svg) | [求助、解决与领取](diagrams/sequence-b.svg) |
| C 经验库 | [类图](diagrams/class-c.svg) | [时效和失效反馈](diagrams/state-c.svg) | [发布、检索、核验和纠错](diagrams/sequence-c.svg) |
| D 社区管理 | [类图](diagrams/class-d.svg) | [举报和内容可见性](diagrams/state-d.svg) | [受理、结案和权限](diagrams/sequence-d.svg) |

**PlantUML 源文件** [类图](class-diagram.puml) · [状态图](state-diagram.puml) · [顺序图](sequence-diagram.puml)

## 阅读说明

- 类名、属性和操作使用业务概念。多重性说明对象如何关联，权限和业务规则写在旁注里。
- 状态图标出触发事件、条件和状态结果。顺序图用分支表示校验失败、越权、空结果、并发冲突等可观察行为。
- NFR-D03 和 NFR-D05 的指标沿用 SRS 中的候选验收口径。D 组的授权委派、资料留存和推送服务选型仍按[核实记录](../docs/07-community-management-and-quality.md#核实记录)跟进。

图源和 SVG 一起更新。在仓库根目录用 PlantUML 运行 `java -jar plantuml.jar -charset UTF-8 -tsvg -nometadata -o diagrams models/*.puml`，渲染输出位于 `models/diagrams/`。
