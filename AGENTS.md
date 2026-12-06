# AGENTS.md

本文件是团队统一编码约定，所有人和 AI 会话必须逐条遵守。
本文件只写通用规则；模块特有规则不得写入本文件。
与其他说明冲突时，以本文件为准；修改约定先改本文件。

## 1. 命名规则
- 包名全小写。
- 类名使用大驼峰。
- 方法名使用小驼峰。
- 变量名使用小驼峰。
- 常量名全大写，单词间用下划线。
- 缩写词按普通单词处理，不单独大写。

## 2. 分层规则
- Controller 只做参数接收与校验、调用 Service、封装 Result。
- Controller 不写业务判断，不直接访问 Mapper。
- Service 只定义接口，不写实现。
- 业务判断一律写在 ServiceImpl。
- Mapper 只做数据访问，不写业务判断。

## 3. 返回规则
- 所有接口返回 `Result<T>{code, message, data, traceId}`。
- 成功时 `code=0`、`message="ok"`。
- 失败时 `data=null`，`code` 非 0，`message` 可读。
- `traceId` 由 `TraceIdFilter` 统一生成或透传，Controller 不手工拼接。
- 禁止直接返回 Map、String、实体或分页对象。

## 4. SQL 规则
- Mapper XML 参数占位只用 `#{}`，禁止 `${}`。
- 动态排序字段必须走白名单。
- 动态表名、列名同样走白名单。
- 前端传入的排序、表名、列名一律不直接拼接。
- SQL 只写在 Mapper XML 或 Mapper 注解中。

## 5. 事务规则
- 只在 ServiceImpl 的 public 方法上标 `@Transactional(rollbackFor = Exception.class)`。
- 禁止在 Controller、Mapper、private 方法上标事务。
- 同类内部调用不触发事务，需要事务时跨 Bean 调用。

## 6. 金额规则
- Java 侧金额统一使用 BigDecimal。
- 数据库金额字段统一 decimal(10,2)。
- 禁止用 double、float 表示金额。
- BigDecimal 比较用 compareTo，不用 equals。
- 除法必须指定 scale 和 RoundingMode。

## 7. 改代码前必读
- 改代码前必读：对应 po、对应 mapper、已有 controller。
- 先读对应 po，确认字段、类型和金额精度。
- 再读对应 mapper，确认 SQL、参数和返回映射。
- 再读已有 controller，确认路径、入参和返回结构。
- 未读完上述文件，不新增接口、不改 SQL、不改返回结构。

## 8. 执行要求
- 新增或修改代码后，逐条对照本文件自检。
- 发现约定冲突，先改本文件并同步团队，不私下绕过。
- 本文件不超过 80 行，新增规则优先合并为短句。