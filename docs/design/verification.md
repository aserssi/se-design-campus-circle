# 第 6 课设计验证记录

**范围**　验证建表脚本、数据库事务及接口文档。网页、Spring Boot 服务和外部推送尚未联调。课堂上展示的 HTTP 状态码和 JSON 都是设计示例。

## 数据库

在隔离的 MySQL Community Server 8.4.6 测试库中执行 [schema.sql](schema.sql)，成功创建 22 张 InnoDB 表和 37 条外键。使用模拟学生及业务记录验证以下约束。

| 类别 | 预期拒绝的写入 | 结果 |
| --- | --- | --- |
| 招募与申请 | 目标人数为 1、重复申请、引用不存在的学生 | 3 项均被拒绝 |
| 通知 | 同一申请重复产生通知、通知没有来源 | 2 项均被拒绝 |
| 互助与招领 | 所需帮助仅为空格、再次确认解决、再次确认领取 | 3 项均被拒绝 |
| 经验 | 重复标记同一经验、官方核验缺少凭据 | 2 项均被拒绝 |
| 举报 | 同人同目标重复创建待处理记录、重复隐藏、用空白理由结案 | 3 项均被拒绝 |

正常对照包括零回复求助直接确认、通过文件编号核验经验、两人独立举报后关联同一条隐藏处置。

## 如何复现两次审批争最后一席

仅在已执行建表脚本的空白测试库使用下面的模拟数据。两条连接使用同一个库，隔离级别为 `READ COMMITTED`。

```sql
INSERT INTO student (id, nickname)
VALUES (1,'甲'), (2,'乙'), (3,'丙'), (4,'丁');
INSERT INTO content (id, kind) VALUES (42,'RECRUITMENT');
INSERT INTO recruitment
  (id, owner_id, category, title, description, campus, capacity, deadline)
VALUES (42,1,'自习','期末复习','数学','嘉定',3,UTC_TIMESTAMP(3) + INTERVAL 1 DAY);
INSERT INTO application
  (id, recruitment_id, applicant_id, status, decided_at)
VALUES (300,42,2,'APPROVED',UTC_TIMESTAMP(3)),
       (301,42,3,'PENDING',NULL),
       (302,42,4,'PENDING',NULL);
```

1. 连接一和连接二分别处理 301、302。按照[锁定与查询顺序](database.md#最后一席的事务顺序)开启事务，第二个连接将申请编号换成 302。第一个连接在提交前暂时保留招募锁。
2. 两边都先请求锁定 42。先获取锁的一方确认申请为待审批且只剩一席，执行成功分支并提交。另一方在获得锁后读到满员，回滚，不再更新。
3. 重新查询申请状态及总人数。若交换请求先后，获批者可以改变，但人数和成功次数必须一致。

```sql
SELECT id, status FROM application WHERE recruitment_id = 42 ORDER BY id;
SELECT 1 + SUM(status = 'APPROVED') AS members,
       SUM(status = 'FULL') AS lost_last_seat
FROM application WHERE recruitment_id = 42;
```

**实测结果**　用两个独立连接同步发起审批，每轮把 301 和 302 恢复为待审批且清空决定时间。30 轮均为 301、302 中恰好一个 `APPROVED`、另一个 `FULL`，加上发起者和原成员，最终为 3/3。此实验只覆盖数据库层两个并发请求的指定场景。

## 契约与追溯

- [OpenAPI 文件](../api/openapi.yaml)通过 OpenAPI 3.0.3 结构校验。共 31 条路径、37 个唯一操作，17 个用例和 3 项非功能需求均能通过扩展字段反查相关操作。
- [课堂接口](../api/README.md#两条课堂接口)的申请请求、申请成功响应、审批成功响应和满员响应均通过各自的结构校验，并与契约示例逐字段一致。
- 补充检查了 12 组合法输入或响应和 20 组应拒绝的样例。覆盖客户端擅自指定申请人编号、举报通知夹带私有字段、经验核验缺失凭据、反馈超过 50 字、零回复求助确认等边界。
- 本次补充验证[状态与字段的一致性](../api/README.md#返回状态与字段一致性)。23 个合法响应均通过，22 个反例均被拒绝，包括待审批却带处理时间、核验类型与标识不符、未达到 10 人就显示精选、异因独立复核却沿用原处置编号。

可在独立 Python 3.12 环境里从仓库根目录运行[校验脚本](../api/check_contract.py)。脚本检查 OpenAPI 结构、四个课堂示例和上述 45 个响应样例，不会访问数据库或向业务服务发请求。

```bash
python -m pip install PyYAML==6.0.5 openapi-spec-validator==0.9.0 openapi-schema-validator==0.9.0 jsonschema==4.26.0
python docs/api/check_contract.py
```

这些检查能确认示例与结构一致。角色隔离、实际响应时间和推送故障恢复仍须按[测试与验收计划](test-plan.md)在应用实现后验证。
