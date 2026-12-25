# 校圈 · M1 结伴流程预演

[课堂展示](docs/design/lesson7.md) · [正式运行环境部署图](docs/design/lesson7.md#三正式运行环境部署图) · [M1 用户故事](https://github.com/aserssi/se-design-campus-circle/milestone/1) · [自动检查](https://github.com/aserssi/se-design-campus-circle/actions/workflows/ci.yml)

本次对应 [#18](https://github.com/aserssi/se-design-campus-circle/issues/18)、[#19](https://github.com/aserssi/se-design-campus-circle/issues/19)、[#20](https://github.com/aserssi/se-design-campus-circle/issues/20)、[#21](https://github.com/aserssi/se-design-campus-circle/issues/21) 的部分功能。预演可从发起三人招募一直走到看见审批结果。使用本地模拟身份，暂不收集联系方式。代码仅在 demo 模式提供这些接口。请使用虚构数据，不要在公网或共享机器上开放演示服务。

## 准备空白数据库

使用 Java 21、Maven 3.9、Node.js 22.12 以上和 MySQL 8.4。在仓库根目录打开终端。请用独立的本机数据库账号，演示账号只需要演示库的读写权限。不要使用已有业务数据库。

用具备建库权限的账号在 MySQL 命令行客户端执行下面的命令。两个库分别初始化一次，第二个库仅供自动测试。客户端从项目根目录启动，使用 utf8mb4 字符集。

```sql
CREATE DATABASE campus_demo CHARACTER SET utf8mb4;
USE campus_demo;
SOURCE docs/design/schema.sql
SOURCE scripts/demo.sql

CREATE DATABASE campus_test CHARACTER SET utf8mb4;
USE campus_test;
SOURCE docs/design/schema.sql
SOURCE scripts/demo.sql
```

## 构建和启动

在 PowerShell 中先使用可访问 campus_test 的测试账号。口令在当前终端读取，无需写入文件。使用其他端口时同步调整 DB_PORT。

```powershell
$env:DB_PORT = '3306'
$env:DB_USER = Read-Host '测试库用户'
$env:DB_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host '测试库口令' -AsSecureString)).Password
$env:DB_NAME = 'campus_test'
npm.cmd --prefix web ci
npm.cmd --prefix web run build
mvn.cmd -B -ntp clean verify
```

确认构建成功后，切换至仅有 campus_demo 读写权限的演示账号。若已有构建好的 JAR，可以直接执行这一步。

```powershell
$env:DB_PORT = '3306'
$env:DB_NAME = 'campus_demo'
$env:DB_USER = Read-Host '演示库用户'
$env:DB_PASSWORD = [Net.NetworkCredential]::new('', (Read-Host '演示库口令' -AsSecureString)).Password
java -jar target/campus-circle-0.1.0.jar --spring.profiles.active=demo
```

出现启动成功提示后打开 [本机网页](http://127.0.0.1:8080/)。下课后按 Ctrl+C 停止服务并关闭该终端。后端仅绑定本机回环地址。DB_PORT 默认 3306，服务端口默认 8080。

## 投影时的操作顺序

1. 打开两个独立标签页，分别选择学生甲、乙。甲在四平路校区发布“高数期末复习”，选择自习/备考、目标 3 人，填写描述，保留默认截止时间。发布后显示 1/3。
2. 乙刷新，按校区和分类筛选。选择“查看招募”，填写可选附言并提交。甲刷新，点击“管理申请”或进入已经展开的队列，批准乙。两端刷新都显示 2/3，乙的“我的申请”显示已入队。
3. 丙和丁分别申请。同意一人后，另一条待审批申请会因满员失效。关闭“仅看招募中”可查看已满的帖子。手动顺序点击用于展示页面，两个请求同时到达的情况由并发集成测试验证。
4. 用戊确认公开页面不显示附言。若要验证到期处理，新建一个临近截止的招募，提交申请后等待到期，刷新并查看申请结果。

## 自动化检查

- [后端集成测试](src/test/java/cn/campuscircle/RecruitmentTest.java)使用独立的 campus_test 库。用两条并行请求竞争最后一席，检查一次成功、一次满员、总人数 3/3。其余测试覆盖默认截止时间、筛选、输入校验、身份权限、通知去重、到期审批和后台关闭。
- [网页端到端测试](web/tests/team.spec.js)用独立会话验证桌面与窄屏两端的发布、筛选、申请、审批及刷新。测试会产生数据，请仅在测试库运行。先将服务指向 campus_test 启动，再在另一终端设置 `$env:BROWSER_CHANNEL = 'msedge'` 并执行 `npm.cmd --prefix web test`。CI 使用预装的 Chrome。
- [GitHub Actions](.github/workflows/ci.yml)在推送和 PR 更新时创建独立 MySQL 服务，构建 Vue，运行集成测试，打包并启动 Spring Boot，最后通过浏览器测试检查打包结果。失败时查看对应步骤日志。

**验收范围**　本次只验证 M1 的部分能力。站内通知已随申请写入数据库。真实身份接入、联系方式授权、站内消息、主动结束、独立通知列表和推送故障恢复还需后续开发与验证。单次预演不关闭任何故事。
