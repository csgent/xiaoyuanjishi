# loop

校园闲置互助流转平台后端骨架。传统 Spring MVC + MyBatis 的 WAR 工程，不使用 Spring Boot、任何 starter、Lombok 或前端框架。

## 版本管理

- 远程仓库：<https://github.com/csgent/xiaoyuanjishi>
- 主分支 `main`，提交信息采用 Conventional Commits（`chore` / `feat` / `docs` / `fix`）。

## 技术栈

| 组件 | 版本 / 说明 |
| --- | --- |
| JDK | 17（`maven.compiler.release=17`） |
| Spring Framework | 6.2.11 |
| Spring MVC | 6.2.11（`DispatcherServlet` + XML 配置） |
| MyBatis | 3.5.19 / mybatis-spring 3.0.6 |
| 数据库连接池 | Druid 1.2.23 |
| 分页 | PageHelper 5.3.3 |
| MySQL | 5.7.17（连接驱动 8.0.33） |
| Redis | 5.0（Spring Data Redis 3.4.10 + Lettuce 6.4.2；Jedis 5.2.0） |
| Excel / PDF | Apache POI 5.2.5 / iText 5.5.13 |
| JSP 标签库 | JSTL 3.0.1 |
| 请求校验 | Jakarta Bean Validation 3.0.2 + Hibernate Validator 8.0.1.Final |
| 测试 | JUnit 4.13.2 |
| Servlet | 6.0（`web.xml`） |
| Web 容器 | Tomcat 10.1.61 |
| 打包方式 | `war` |

> 所有直接依赖的版本统一在 `pom.xml` 的 `<properties>` 中维护；运行 `mvn dependency:tree` 可核对实际解析版本。
> Druid、Jedis 当前仅完成依赖引入，骨架的数据源仍为 `DriverManagerDataSource`，Redis 连接仍使用 Lettuce，后续业务接入时再切换。

> Tomcat 10.1 使用 Jakarta EE 9+ 命名空间，因此本项目全部使用 `jakarta.*`，不能部署到 Tomcat 9 或更早版本。

## 目录结构

```text
loop
├─ pom.xml
└─ src/main
   ├─ java/com/csu/loop
   │  ├─ controller/HealthController.java
   │  ├─ common/Result.java
   │  ├─ service/、service/impl/
   │  ├─ mapper/
   │  ├─ po/、dto/、vo/
   │  ├─ interceptor/
   │  ├─ aspect/
   │  └─ config/
   ├─ resources
   │  ├─ spring-context.xml
   │  ├─ springmvc.xml
   │  ├─ mybatis-config.xml
   │  └─ jdbc.properties
   └─ webapp/WEB-INF/web.xml
```

## 构建

前置条件：JDK 17、Maven 3.9+。

```bash
mvn clean package
```

构建成功后生成：

```text
target/loop.war
```

全量单元测试：

```bash
mvn -B test
```

共 132 个测试，覆盖公共工具、DTO 校验、图片存储、物品检索/筛选项/详情聚合、推荐、消息、通知、订单、捐赠审核事件、M11 看板与日聚合任务、API-42/API-43 的审核与举报处置单元测试（22 条），以及 API-44/API-45 的个人资料与四类业务记录单元测试（12 条），全部通过。API-41 待审列表与真实事务回滚由 `scripts/acceptance_admin_audit.ps1` 做 HTTP+数据库验收；API-44/API-45 的字段白名单、学号掩码、认证状态、四类记录条件和分页见 [接口文档](docs/API-44-45-个人资料与个人业务记录.md)。

管理端审核工作台页面入口为 `/admin`（默认上下文下为 `/loop/admin`），使用管理员账号登录后可完成待审列表、批量通过、单条通过/驳回（下架或删除）和举报处置，所有写操作都需填写结论理由。页面为 JSP + 原生 JS/CSS（`AdminPageController`、`WEB-INF/views/admin.jsp`、`static/js/admin.js`、`static/css/admin.css`），不引入前端框架。浏览器验收脚本为 `scripts/ui-acceptance/ui-acceptance.mjs`（Playwright Core + 本机无头 Edge），实测 102 项流程断言通过、0 失败，日志与截图位于 `target/ui-acceptance.log`、`target/ui-test/`；运行方式和覆盖范围见 [接口文档 6.2 节](docs/API-41-43-待审审核与举报处置.md)。

个人中心 `/profile` 与信用档案 `/credit` 同样为 JSP + 原生 JS/CSS（`ProfilePageController`、`WEB-INF/views/profile.jsp`、`credit.jsp`、`static/js/profile.js`、`credit.js`、`static/css/profile.css`）。个人中心可维护昵称、头像、校区与联系方式，学号和认证状态只读；四类业务记录通过同一个 `GET /api/profile/records?type=item|order|donation|skill` 入口复用分页结构。未认证用户的资料页展示「去认证」引导。浏览器验收脚本为 `scripts/ui-acceptance/profile-credit-acceptance.mjs`，实测 129 项断言通过、0 失败，日志与截图位于 `target/ui-test/profile-credit-acceptance.log`、`target/ui-test/`。

### 用户端主链路页面（2026-12-19 补齐）

登录 `/login` 后，可从首页/集市走完整链路：`/search` 搜索、`/items/{id}` 详情、`/items/new` 发布与 `/items/{id}/edit` 编辑、`/my-items` 我的闲置、`/orders` 流转单（确认/取消/发起预约）、`/appointments` 面交预约（创建/取消/核销）、`/messages` 消息中心，另有 `/profile`、`/credit`、`/admin`。页面控制器为 `ItemPageController`、`SearchPageController`、`OrderPageController`、`AppointmentPageController`、`MessagePageController`、`AuthPageController`，静态资源为 `static/js/{home,search,item-detail,item-form,my-items,orders,appointments,messages,login}.js` 与 `static/css/pages.css`，仍为 JSP + 原生 JS/CSS。

- 首页与 `GET /api/items` 的物品流、分类已改为查询 `t_item` / `t_category`；演示物品单独放在 `sql/demo_seed.sql`（可选加载），旧版 `empty/fail` 演示后门已移除。
- 已有数据库升级请执行 `sql/upgrade_notify_audit.sql`（补消息去重唯一索引与 `REPORT_ACCEPTED` 等模板）。
- 端到端冒烟：`powershell -ExecutionPolicy Bypass -File scripts\e2e-smoke.ps1`（发布→审核→首页/搜索→交换→确认→预约→核销→订单/信用/通知断言；脚本自建两条物品并在 finally 中清理数据、恢复信用分）。2026-12-19 实测 36 项断言通过、0 失败。

## 部署与启动

### 方式一：根上下文（访问 `/api/health`）

把 `loop.war` 复制为 Tomcat 的 `ROOT.war`，启动后应用上下文为 `/`：

```bat
copy target\loop.war %CATALINA_HOME%\webapps\ROOT.war
%CATALINA_HOME%\bin\startup.bat
```

访问：

```text
http://localhost:8080/api/health
```

期望响应（HTTP 200，`Content-Type: application/json`）：

```json
{"code":0,"message":"ok","traceId":"<traceId>"}
```

`traceId` 每次请求由 `TraceIdFilter` 生成（或透传请求头 `X-Trace-Id`），并同时写入响应头；上例仅为占位。

### 方式二：默认上下文（访问 `/loop/api/health`）

```bat
copy target\loop.war %CATALINA_HOME%\webapps\loop.war
%CATALINA_HOME%\bin\startup.bat
```

访问：

```text
http://localhost:8080/loop/api/health
```

### 停止

```bat
%CATALINA_HOME%\bin\shutdown.bat
```

## 配置说明

- `src/main/resources/jdbc.properties`：MySQL 与 Redis 连接参数，默认 `root/root`，请按本机环境修改。
- `spring-context.xml`：根容器、数据源、MyBatis、事务、Redis、AOP，以及 `@Scheduled` 定时任务（`task:annotation-driven`，线程池 `appointmentScheduler`）。
- `springmvc.xml`：只扫描 `controller` 包，注册注解驱动、Jackson JSON 转换器与 `/api/**` 登录拦截器。
- `mybatis-config.xml`：MyBatis 全局设置；Mapper XML 后续放到 `src/main/resources/mapper/`。
- `web.xml`：Servlet 版本 **6.0**，命名空间为 `https://jakarta.ee/xml/ns/jakartaee`。
- `upload.properties`：上传目录默认为 `${user.home}/campus-loop/uploads`，图片长边压缩到 1200 像素，JPEG 质量 0.8。

写接口的请求体通过 `@Valid` 触发 Jakarta Bean Validation，长度、必填和状态取值不符合约定时统一返回 `20001`。Service 层仍保留业务状态、权限和并发校验，DTO 校验只承担参数入口的约束检查。

数据库和 Redis 均已完成业务接入：健康检查执行 `SELECT 1` 探测数据库（`data.db=up/down`），不依赖 Redis；Redis 连接工厂为 `lazy-init`，Redis 未启动时登录锁定等能力自动降级为进程内实现，不影响 `/api/health`。`OrderTimeoutJob` 每 60 秒扫描一次，把待确认超过 30 分钟的流转单自动取消并成对释放物品（M03 追问②）。

## 数据库

`sql/schema.sql` 共建 18 张表：手册要求的 15 张业务表，加 `t_appointment_slot`、M11 的 `t_stat_daily` 与 `t_donation_audit`。`t_appointment_slot` 只保存 `(slot_start, place, booked)`，用于 M05「同一时段同一地点 10 个名额」的条件更新占位，避免并发超发；`t_stat_daily` 保存每日看板汇总，以 `stat_date` 主键幂等覆盖写；`t_donation_audit` 为不可变审核事件表，解决 `t_donation.updated_at` 会被后续业务改写导致历史捐赠量漂移的问题，三张表是对「15 张表」字面口径的已知偏离。存量库升级须先执行 `sql/upgrade_donation_audit.sql`（建表并回填存量审核事件），再执行 `sql/upgrade_stat_daily.sql`；`sql/schema.sql` 与 `sql/data.sql` 均可重复执行。

本次安全对齐保留上述 18 张表、4 个账号和现有扩展错误码与依赖。手册严格最小集要求的 15 张表、3 个账号以及移除 Redis/AOP/iText/ZXing 等改动未执行，因为它们会破坏已经完成的 M05 名额控制、双社团审核和凭证/登录锁定等能力。

## 接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/health` | 健康检查，返回 `{"code":0,"message":"ok","data":{"db":"up"},"traceId":"<traceId>"}` |
| POST | `/api/upload/image` | 上传单张图片，表单字段 `file`，返回带上下文的可访问地址；类型不符 `20002`、超 5MB `20003` |
| POST | `/api/upload/images` | 批量上传，表单字段 `files`，最多 6 张，任一失败整批作废 |
| POST | `/api/auth/login` | 登录，入参 `{account,password}`，成功后写会话并返回用户信息 |
| POST | `/api/auth/logout` | 退出登录，销毁会话 |
| GET | `/api/auth/me` | 当前登录用户，返回 `role`、`creditScore` 等 |
| PUT | `/api/auth/password` | 修改密码，入参 `{oldPassword,newPassword}` |
| POST | `/api/items` | 发布物品，返回新物品 id，初始状态 `0`（待审核） |
| GET | `/api/items/mine` | 我的物品，参数 `status`、`pageNum`，每页 12 条 |
| GET | `/api/items/search` | API-31 在售物品检索：关键词匹配标题或描述，分类/成色/价格区间/校区组合筛选，排序白名单，分页默认 12、上限 50，空结果带 `NO_MATCH` 或 `FILTER_TOO_STRICT` |
| GET | `/api/items/filters` | API-32 筛选项字典：分类、成色、当前在售校区、价格区间、关键词长度与分页上限 |
| GET | `/api/items/{id}` | API-33 物品详情：聚合图片、卖家信用等级与最多 4 条同类在售推荐；已删除或不存在的物品返回 `30001` |
| PUT | `/api/items/{id}` | 编辑物品，仅发布者本人可改 |
| PUT | `/api/items/{id}/status` | 上下架，入参 `{status:1}` 或 `{status:3}`；兼容 `/{id}/shelf?status=` |
| DELETE | `/api/items/{id}` | 删除物品（逻辑删除），存在进行中流转单时拒绝 |
| GET | `/api/admin/items` | API-41 待审物品列表：按提交时间升序、id 升序，每页 12 条；返回标题、封面图 `coverUrl`、发布人信用分 `publisherCreditScore` 与历史违规次数 `violationCount`；仅 `admin` |
| POST | `/api/admin/items/{id}/audit` | API-42 单条审核，入参 `{approved,reason?,targetStatus?}`；通过置 `1`；驳回必须带 `reason`，`targetStatus` 缺省 `3`（下架）、可传 `4`（删除）；驳回时关联待处理举报成立、通知发布人；仅 `admin` |
| POST | `/api/admin/items/{id}/reject` | API-42 单条驳回（与 `audit` 的 `approved=false` 等效），入参 `{reason,targetStatus?}`，理由为空返回 `20001`；仅 `admin` |
| POST | `/api/admin/items/batch-approve` | API-42 批量通过，入参 `{itemIds,reason?}`，逐条条件更新 `0→1`，任一条影响行数为 0 则整体回滚并返回「部分物品状态已变化，请刷新」；最多 100 条，兼容 `/api/admin/items/batch-audit`；仅 `admin` |
| POST | `/api/admin/reports/{id}/handle` | API-43 举报处置，入参 `{accepted,reason}`；成立（`true`）时举报置 `1`、物品下架 `3`、发布人按 `REPORT_VALID` 扣 15 分并写举报处置与下架流水；不成立（`false`）时举报置 `2` 并通知举报人；`accepted` 兼容 `approved`、`reason` 兼容 `remark`；仅 `admin` |
| POST | `/api/orders/exchange` | 发起交换，入参 `{targetItemId,myItemId}`，锁定两件物品并生成 `EX` 单 |
| POST | `/api/orders/consign` | 发起寄售，入参 `{targetItemId}`，只锁定目标物品并生成 `CS` 单 |
| POST | `/api/orders/{id}/confirm` | 接收方确认流转单，条件更新 `0→1` |
| POST | `/api/orders/{id}/cancel` | 参与方取消，入参 `{reason}`，`0/1/2→4` 并成对解锁物品 |
| GET | `/api/orders/mine` | 我的流转单，参数 `status`、`pageNum`，每页 12 条；兼容 `/api/order/my` |
| POST | `/api/appointments` | 创建面交预约，入参 `{orderId,slotStart,slotEnd,place}`，时间格式 `yyyy-MM-dd HH:mm[:ss]`，返回 id 与 8 位 `verifyCode` |
| POST | `/api/appointments/verify` | 核销预约，入参 `{verifyCode,orderNo?}`；同一核销码只生效一次，流转单 `2→3`、双方各 +5 分 |
| POST | `/api/appointments/{id}/cancel` | 参与方取消预约，开始前一小时内不可取消，取消后释放名额并将流转单 `2→4` |
| GET | `/api/appointments/mine` | 我的预约，参数 `status`、`pageNum`，每页 12 条；每次查询前顺带扫描超时预约 |
| POST | `/api/skills` | 发布技能，入参 `{offerTags,needTags,channels}`（逗号分隔），返回新技能 id |
| GET | `/api/skills` | 技能大厅，参数 `pageNum`、`pageSize`（默认 10），按匹配度降序、同分发布时间倒序 |
| GET | `/api/skills/{id}` | 技能详情，含实时 `matchLevel` 与 `canInvite`；不存在或已关闭返回 `80001` |
| POST | `/api/skills/{id}/invite` | 发起互换邀约，入参 `{message}`（可选附言），留痕并给对方发站内消息 |
| POST | `/api/donations` | API-23 提交捐赠申请，入参 `{itemId,clubId}`，物品须属于本人且在售，申请后物品锁定 `1→2` |
| GET | `/api/donations/pending` | API-24 本社团待审核捐赠列表，参数 `pageNum`，每页 12 条；仅社团账号 |
| POST | `/api/donations/{id}/review` | API-25 审核捐赠，入参 `{approved}` 或 `{status:1/2}`，通过时可附 `{purpose}`，驳回时可附 `{rejectReason}`；仅社团账号 |
| GET | `/api/donations/credential/{credentialNo}` | API-26 按凭证号查询凭证只读信息，捐赠人学号脱敏 |
| GET | `/api/donations/credential/{credentialNo}/pdf` | 下载捐赠凭证 PDF（iText 生成，含验真二维码），直接输出流不落盘 |
| GET | `/api/credits/summary` | API-27 本人积分摘要，返回 `creditScore`、实时 `level`、`canPublish` 与 `publishThreshold=60`；兼容 `/api/credit/summary` |
| GET | `/api/credits/logs` | API-28 本人积分流水，参数 `pageNum`、`pageSize`，按时间倒序分页；兼容 `/api/credit/logs` |
| POST | `/api/reviews` | API-29 提交评价，入参 `{orderId,score?,content?,tags?,isAnonymous?}`；也可用路径 `/api/orders/{orderId}/review`，请求体只需评价内容 |
| POST | `/api/credits/appeals` | API-30 提交积分申诉，入参 `{reason,creditLogId?,bizNo?,ruleCode?,evidence?}`；兼容 `/api/credit/appeals` 与 `/api/appeals` |
| GET | `/api/dashboard/overview` | API-39 看板总览：T-1 发布量、成交量、成交率、捐赠量、违约率、活跃用户数与指标口径 `meta`；仅 `admin` |
| GET | `/api/dashboard/trend` | API-40 看板趋势：`days` 缺省 30、允许 1~90，返回连续日期、发布/成交双序列与 `points`，缺失日补 0；仅 `admin` |
| POST | `/api/dashboard/aggregate` | M11 手动补跑日聚合：`date` 缺省昨日（`yyyy-MM-dd`，只允许今日之前），按统计日幂等覆盖写；仅 `admin` |
| GET | `/api/profile` | API-44 资料聚合：当前登录用户的昵称、头像、校区、联系方式、认证状态、信用分与实时等级，学号掩码返回 |
| PUT | `/api/profile` | API-44 修改资料：只允许 `nickname`、`avatar`、`campus`、`phone`；显式传入学号或认证状态返回 `10002`，白名单外字段同样拒绝 |
| GET | `/api/profile/records` | API-45 四类个人业务记录统一分页：`type=item/order/donation/skill`（必填）、`pageNum`、`pageSize`（默认 12、上限 50）；查询强制绑定会话用户 |

API-31～API-33 的参数、排序白名单、空结果口径与返回字段见 [接口文档](docs/API-31-33-物品检索筛选与详情.md)；10 万条数据的列表响应、执行计划截图和详情三次查询证据见 [性能验收报告](docs/物品检索与详情性能验收报告.md)。

M11 数据看板（API-39～API-40）只读每日汇总表 `t_stat_daily`。`AggregateJob` 每日 01:00 聚合昨日并覆盖写，应用启动时补跑一次昨日；`POST /api/dashboard/aggregate` 可在调度失败后按日手动补跑，重复执行不新增行、不重复计数。捐赠量按不可变审核事件表 `t_donation_audit` 统计，通过与拒绝事件在捐赠审核同一事务写入；存量库升级需先执行 `sql/upgrade_donation_audit.sql`，再执行 `sql/upgrade_stat_daily.sql`。指标口径、趋势补零规则、字段与验收记录见 [API-39～API-40 数据看板与日聚合任务](docs/API-39-40-数据看板与日聚合任务.md)。

待审审核与举报处置（API-41～API-43）：待审列表按 `created_at ASC, id ASC` 返回 `status=0` 且未逻辑删除的物品，信用分实时取 `t_user.credit_score`，历史违规次数为该用户 `t_credit_log.change_value < 0` 的流水条数。批量通过与单条通过均为 `UPDATE t_item SET status=1 WHERE id=? AND status=0` 条件更新；批量方法上的 `@Transactional(rollbackFor = Exception.class)` 在遇到第一条影响行数不为 1 时抛出异常，此前更新全部回滚。驳回必须给理由（空白返回 `20001`），`targetStatus` 只允许 `3` 下架（缺省）或 `4` 删除，写 `t_oper_log(oper_type=ITEM_AUDIT)` 并发送 `AUDIT_RESULT` 站内消息；若物品存在待处理举报，同一事务内将其逐条置为成立 `1`，回填 `handle_user/handle_remark/handled_at`，并按 `REPORT_VALID` 对发布人扣分（业务单号 `REPORT_{举报id}`），管理员自身信用分不参与任何变动。举报成立时在同一事务内完成举报置 `1`、物品置 `3`、按规则扣 15 分并写信用流水、`REPORT_HANDLE` 与 `ITEM_OFF_SHELF` 操作流水；不成立时举报置 `2` 并通过 `REPORT_RESULT` 模板通知举报人；重复处置返回 `90002`。存量库需执行 `sql/upgrade_admin_audit.sql` 补消息模板（幂等，不改表结构）。参数、字段、错误码与验收记录见 [API-41～API-43 待审审核与举报处置](docs/API-41-43-待审审核与举报处置.md)。

API-44/API-45（个人资料与个人业务记录）：`GET /api/profile` 聚合当前用户资料，学号按前 4 后 2 掩码（`MaskUtil.account`），信用分与等级按 `t_user.credit_score` 实时计算；`PUT /api/profile` 只写 `nickname`、`avatar`、`campus`、`phone` 四列，Service 层显式拒绝非空的 `studentNo` 与 `authStatus`（即使值与当前相同，返回 `10002`），DTO 用 `@JsonAnySetter` 收集并拒绝其他白名单外字段，更新后返回最新聚合资料。`GET /api/profile/records` 以 `type=item/order/donation/skill` 分发到 Item/Order/Donation/Skill 的对应 Mapper，归属条件全部写进 SQL（`owner_id`、发起方或接收方、`donor_id`、`user_id`），不存在先查全部再内存过滤；四个类型返回同一 `PageResult<UserRecordVO>` 结构，统一提供 `type/id/title/subtitle/status/statusText/createdAt` 等字段，分页在 Mapper XML 中 `LIMIT`，`total` 独立 COUNT；订单与捐赠只为当前页 ID 批量补充标题/社团名。规则、字段表、示例与验收记录见 [API-44～API-45 个人资料与个人业务记录](docs/API-44-45-个人资料与个人业务记录.md)。

管理端审核工作台：`GET /admin` 由 `AdminPageController` 返回 `admin.jsp`，静态资源为 `static/js/admin.js`、`static/css/admin.css`。页面复用现有登录与 `/api/admin/**` 接口：未登录或非管理员只显示登录门禁；待审列表按提交时间升序分页展示标题、封面、发布人信用分、历史违规次数；支持本页全选/批选、批量通过、单条通过/驳回（驳回填理由并可选 `3` 下架或 `4` 删除）和举报处置（成立/不成立 + 理由）。空理由在页面先拦截且服务端仍校验；批量通过状态冲突时显示「部分物品状态已变化，请刷新」，随后刷新列表并保留仍有效的勾选；写操作成功后重新拉取列表，信用分与违规次数实时更新。动态文本使用 `textContent` 写入。Playwright 浏览器验收见 [接口文档 6.2 节](docs/API-41-43-待审审核与举报处置.md)。

`/api/**` 默认要求登录：白名单为 `/api/auth/login`、`/api/health` 与公开的凭证验真接口 `/api/donation/credential/**`。未登录返回 `10001`，角色不足返回 `10002`，账号或密码错误返回 `10003`，账号停用返回 `10004`，原密码错误返回 `10005`，连续输错 5 次后锁定 15 分钟并返回 `10006`（Redis 键 `loop:login:fail:{账号}`，Redis 不可用时降级为进程内计数）。

物品状态：`0` 待审核、`1` 在售、`2` 已锁定、`3` 已下架、`4` 已删除。发布不修改 `owner_id`；寄售价格必须大于 0 且最多两位小数；交换模式必须填写 `expectItem`；信用分低于 60 返回 `30003`，在售超过 10 件返回 `30004`。已锁定物品不允许编辑，任何字段修改都返回 `30002`（与手册验收口径一致）。

技能交换：`offerTags` 与 `needTags` 不可同时为空（否则返回 `20001`），单组去重后最多 8 个、单个标签最长 20 字，标签与附言会 trim 并过滤敏感词。匹配度只在查询时计算、不落库：我可提供 ∩ 对方期望、我期望 ∩ 对方可提供，两次都命中为 `2`（双向匹配），一次为 `1`（单向匹配），均无为 `0`；大厅先按匹配度降序，同分按发布时间倒序。技能交换不生成流转单、不涉及核销与金额，也不改动 `t_item`/`t_order`。邀约要求发起人已有可提供技能（否则返回 `80003`），不能邀约自己（`80002`）；邀约记录写入 `t_oper_log`（`oper_type=SKILL_INVITE`），对方通过 `t_message` 的 `SKILL_INVITE` 模板收到站内通知。

流转单 `mode` 为 `0` 交换、`1` 寄售。流转单状态：`0` 待确认、`1` 已确认、`2` 待面交、`3` 已完成、`4` 已取消、`5` 已违约。状态机仅允许 `0→1`、`1→2`、`2→3`、`0→4`、`1→4`、`2→4`、`2→5`。交换单生成后两件物品均为 `2`，寄售单只锁定目标物品；取消、超时、违约三条结束路径都在同一事务内成对解锁；核销完成时在同一事务内把占用物品置为 `3` 已下架。流转错误码：`40001` 单据不存在、`40002` 状态不允许、`40003` 物品已被抢先、`40004` 不能对自己或同一件物品发起流转。

面交预约：只有 `1` 已确认的流转单可以创建预约，创建时流转单条件更新 `1→2`；`slotStart` 必须晚于当前时间，时间统一截断到分钟后再占名额；同一 `slotStart` + `place` 上限 10 单，超出返回 `50001`。名额用 `t_appointment_slot(slot_start, place)` 的 `booked = booked + 1 WHERE booked < 10` 条件更新原子占用，取消与超时释放名额，并发下不会超发；订单取消或违约时若存在待核销预约，会在同一事务内自动取消预约并释放名额。核销码为 8 位数字且在整表唯一，核销要求预约 `0` 待核销、未过 `slotEnd + 24h`、流转单号（如传）一致；成功后预约 `0→1`、流转单 `2→3`、双方按 `FINISH` 各 +5 分并收到 `ORDER_DONE` 消息，重复提交同码返回 `50002` 且不会重复加分。取消要求开始时间严格晚于一小时之后，否则返回 `50004`；成功后预约置 `2` 并释放名额，流转单仍为 `2` 时关闭为 `4`（若订单已被取消/违约则跳过，避免重复关闭导致回滚）。超时扫描由 `AppointmentTimeoutJob` 每分钟触发，也在核销与我的预约查询前惰性触发；每条预约在独立事务中关闭，单条异常不影响整批。预约置 `2`、流转单 `2→5`、双方按 `NO_SHOW` 各 -10 分并收到 `ORDER_BREACH` 消息，物品成对解锁；积分流水以 `(user_id, rule_code, biz_no)` 唯一键兜底，重复触发不会重复加分。预约错误码：`50001` 时段已满、`50002` 核销码无效、`50003` 预约不存在、`50004` 开始前一小时内不可取消。

公益捐赠：捐赠状态 `0` 待审核、`1` 已通过、`2` 已驳回，只能从 `0` 一次性流转，重复审核返回 `40002` 且不会生成第二个凭证号。申请只接受本人在售物品（非本人 `10002`，非在售 `30002`），成功后物品锁定 `1→2`，该锁同时防止同一物品被重复捐赠或再次下单。审核仅限接收社团本尊：`club_id` 与操作社团不一致返回 `60002`，该校验在 Service 层以数据库数据为准，不依赖前端隐藏；拦截器 `@RequireRole` 只是第一道门禁。通过时在同一事务内条件更新状态、写入用途、生成凭证号、把物品从锁定置为已下架 `2→3`，并向捐赠人发送 `DONATION_RESULT` 站内通知；凭证号格式 `CSU + yyyyMM + 6 位流水`（如 `CSU202612000001`），按月重置，取号用 `SELECT ... FOR UPDATE` 串行化，唯一性由 `uk_credential_no` 唯一索引兜底——冲突时自动换一个流水号重试一次，二次冲突返回 `60001`。驳回时写入 `rejectReason`、把物品解锁回在售 `2→1`（条件更新，行数不符则整体回滚）并通知捐赠人。凭证 PDF 由 iText 5.5.13 在下载时按需渲染（嵌入中文字体子集，含凭证号、脱敏捐赠人、物品、接收方、用途与内容为凭证号的验真二维码），全程内存字节流不落盘；渲染失败返回 `50000`「凭证生成失败，请稍后重新下载」，不影响已生效的审核结果。凭证查询返回只读信息，学号脱敏为前 4 后 2（如 `2023**01`）。捐赠错误码：`60001` 凭证号冲突、`60002` 无权审核其他社团的申请、`60003` 捐赠申请或凭证不存在。

积分与评价：积分变更只在 `CreditServiceImpl.change` 内完成。该方法先用 `INSERT IGNORE INTO t_credit_log` 原子占位 `uk_credit_biz(user_id, rule_code, biz_no)`，仅插入成功的那次请求执行 `t_user.credit_score = credit_score + delta` 的数据库原子自增并回填流水 `after_value`，不再先查流水再加分；调用方事务回滚时占位与加分一起回滚。因此对同一用户并发加分不会丢失更新，同一业务事实重复触发不会重复加分。新增积分变动一律由 `CreditRuleEngine.delta(ruleCode)` 读取规则分值，不写死奖励数字。等级只读 `t_user.credit_score` 实时计算：90 分及以上优秀、70—89 良好、60—69 一般、60 以下受限；发布权限沿用物品发布时“信用分低于 60 拒绝”的实时判断，不维护额外标记。

评价（API-29）：仅已完成流转单（`order_status=3`）的发起方或接收方可评价对方，非当事人返回 `10002`，状态不符返回 `40002`。同一流转单同一评价人重复提交返回 `70001`，由 `uk_order_from(order_id, from_user_id)` 兜底；写入评价后按 `CreditRuleEngine.delta("GOOD_REVIEW")` 取分值，并调用 `CreditService.change(...)` 给被评价人加分，奖励业务单号为 `REVIEW_` 加流转单号。同一对用户在 7 天内存在任一方向的评价时，后一次评价仍保存但不计分（返回 `creditAwarded=false`、`creditDelta=0`）；评价事务使用 `READ_COMMITTED`，在按用户 id 升序锁定双方用户行后重新读取已提交评价，避免并发请求借旧快照同时通过防刷检查。评分缺省 5，匿名标识缺省 0。

申诉（API-30）：当前表结构没有独立申诉表，申诉作为待办受理记录写入 `t_oper_log`：`oper_type=CREDIT_APPEAL`、`oper_desc` 保存理由及可选的关联流水/业务单号/规则/凭证，`client_ip` 记录直连地址，接口返回 `status=PENDING`。提交申诉不改积分，等候管理员人工审核。

## 认证与会话

- 会话保存在服务端 Session，`web.xml` 的 `session-timeout` 为 30 分钟；不使用 JWT。
- 登录成功后旧会话会被销毁并重建，避免会话固定攻击；会话只保存 `userId`、`role`、`clubId`。
- 密码摘要统一走 `PasswordEncoder`，实现类 `Sha256PasswordEncoder` 与 `sql/data.sql` 中的 `SHA2(password, 256)` 保持一致，禁止在业务代码中自行比较密码。
- 新密码要求 8-20 位，且同时包含字母和数字。
- 拦截器只判断「能否进入」，资源归属（是否本人/本社团）由 Service 依据会话中的 `userId` 判断。
- `@RequireRole` 可标注在类或方法上，方法级优先；角色值见 `com.csu.loop.common.Role`。
