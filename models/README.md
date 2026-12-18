# 校圈分析模型

模型依据 [SRS v1.0](../docs/srs.md) 的 17 个功能用例和 3 项非功能需求。从[需求分析规约 v1.0](../docs/requirements-analysis.md)按类名反查职责和需求，或从[追溯矩阵 v1](../docs/requirements-traceability.md)按需求编号查到具体类、状态或交互。

| 模块 | 类图 | 状态图 | 顺序图 |
| --- | --- | --- | --- |
| A 结伴招募 | [类图](diagrams/class-a.svg) | [招募和申请](diagrams/state-a.svg) | [A 组用例](#a-结伴招募) |
| B 互助与招领 | [类图](diagrams/class-b.svg) | [求助和招领](diagrams/state-b.svg) | [B 组用例](#b-互助与招领) |
| C 经验库 | [类图](diagrams/class-c.svg) | [时效和失效反馈](diagrams/state-c.svg) | [C 组用例](#c-经验库) |
| D 社区管理 | [类图](diagrams/class-d.svg) | [举报和内容可见性](diagrams/state-d.svg) | [D 组用例](#d-社区管理) |

## 顺序图

### A 结伴招募

| 用例编号 | 顺序图 |
| --- | --- |
| UC-A01 | [发布结伴招募](diagrams/sequence-a01.svg) |
| UC-A02 | [筛选结伴招募](diagrams/sequence-a02.svg) |
| UC-A03 | [提交结伴申请](diagrams/sequence-a03.svg) |
| UC-A04 | [审核结伴申请](diagrams/sequence-a04.svg) |
| UC-A05 | [结束结伴招募](diagrams/sequence-a05.svg) |

### B 互助与招领

| 用例编号 | 顺序图 |
| --- | --- |
| UC-B01 | [发布校园求助](diagrams/sequence-b01.svg) |
| UC-B02 | [回应校园求助](diagrams/sequence-b02.svg) |
| UC-B03 | [查看求助进展](diagrams/sequence-b03.svg) |
| UC-B04 | [确认求助结果](diagrams/sequence-b04.svg) |
| UC-B05 | [发布招领并确认领取](diagrams/sequence-b05.svg) |

### C 经验库

| 用例编号 | 顺序图 |
| --- | --- |
| UC-C01 | [发布校园经验](diagrams/sequence-c01.svg) |
| UC-C02 | [检索校园经验](diagrams/sequence-c02.svg) |
| UC-C03 | [查阅并核验经验时效](diagrams/sequence-c03.svg) |
| UC-C04 | [标记经验有效](diagrams/sequence-c04.svg) |
| UC-C05 | [提交并核实失效反馈](diagrams/sequence-c05.svg) |

### D 社区管理

| 用例编号 | 顺序图 |
| --- | --- |
| UC-D01 | [提交举报并查看结果](diagrams/sequence-d01.svg) |
| UC-D02 | [处置举报并留痕](diagrams/sequence-d02.svg) |

[NFR-D05 通知中断与恢复](diagrams/sequence-notification.svg)补充 UC-A03 和 UC-A04 的通知场景。NFR-D03 的性能验收口径见 UC-C02，NFR-D04 的权限边界见 UC-D01 和 UC-D02。

**PlantUML 源文件** [类图](class-diagram.puml) · [状态图](state-diagram.puml) · [顺序图](sequence-diagram.puml)

## 阅读与互查

- 状态图标出触发事件、条件和状态结果。顺序图按用例独立展示主流程和对应的异常分支。
- NFR-D03 和 NFR-D05 的指标沿用 SRS 的候选验收口径。授权委派、资料留存和推送服务选型仍按 [D 组核实记录](../docs/07-community-management-and-quality.md#核实记录)跟进。
- [第 4 课组间互查记录](peer-review.md)列出了五条意见及相应修订。

图源和对应 SVG 一起更新。在仓库根目录使用 PlantUML 1.2025.10 执行 `java -jar plantuml.jar -charset UTF-8 -tsvg -nometadata -o diagrams models/*.puml`。输出位于 `models/diagrams/`。
