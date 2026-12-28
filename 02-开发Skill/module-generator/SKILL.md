---
name: jianai-module-generator
description: 在"剪爱"连锁理发门店预约平台（Spring Boot 3 + Vue3 + MySQL + Redis + RabbitMQ）中按四层架构生成或扩展业务模块。当用户要求"新增/创建/添加 XX 功能、模块、接口、字段"，需要生成 Controller/ApplicationService/领域实体/Repository/DTO/Flyway 迁移脚本/单测，或实现预约状态机、会员储值扣减、并发防重、消息投递等业务时使用。生成代码严格遵守 controller→application→domain←infrastructure 单向依赖，统一返回 Result<T>，事务仅限 application 层。
---

# 剪爱 · 业务模块生成器

> 把"剪爱"项目的分层、命名、事务、异常、并发、消息等约定固化，让 AI 生成的代码不破坏架构。
> 本 Skill 的一切规范必须与《开发架构视图 V2（包结构）/ V7（编码规范）》逐字一致。

## 1. 适用场景

- **新增业务模块**：如给"剪爱"加"优惠券 coupon""评价 review"模块
- **扩展已有模块**：为 `appointment` 补"改期""技师确认"等接口
- **实现核心业务规则**：预约状态机流转、会员储值扣减与退费、排队叫号、并发防重复预约
- **生成配套资产**：DTO、Flyway 迁移脚本、单元测试、OpenAPI 片段
- **接入横切关注点**：Redis 缓存、RabbitMQ 消息投递、幂等控制、分布式锁

**不适用**：纯前端页面（走前端规范）；初始化工程骨架（用 `jianai-project-scaffold`）。

## 2. 前置条件

生成前必须确认（缺少则**先向用户询问，不得臆造**）：

1. 模块名（小写，须属 7 个一级模块之一）与业务意图一句话
2. 涉及的领域实体与关键字段（含类型、是否必填、约束）
3. 接口清单：HTTP 方法、路径、请求/响应字段
4. **是否涉及状态流转**：涉及则必须先确认状态枚举与合法迁移（本项目核心对象见 §4.4）
5. **是否涉及并发**：涉及则确认防重策略（乐观锁 / 分布式锁 / 唯一约束 / 幂等表）
6. **是否涉及异步**：涉及则确认消息主题、生产者/消费者、投递语义与重试
7. 数据量级假设（用于决定是否加索引/缓存）

## 3. 执行步骤

1. **先写契约**：在 `docs/api/openapi.yaml` 登记接口（路径 `/api/v1/<module>/...`），再写代码。
2. **生成四层骨架**：按 `templates/` 逐层生成（模板已内置本项目规范，不要凭空手写）：
   - `templates/Controller.java.tpl` → `controller/<Entity>Controller.java`
   - `templates/ApplicationService.java.tpl` → `application/<Entity>ApplicationService.java`
   - `templates/Entity.java.tpl` → `domain/<Entity>.java`
   - `templates/Repository.java.tpl` / `RepositoryImpl.java.tpl` → 接口入 domain，实现入 infrastructure
3. **逐层填充**（职责边界见 §4.1）：
   - **Controller**：`@Valid` 校验 + 路由，**不写业务逻辑**，不调用 Repository
   - **ApplicationService**：用例编排，事务边界标注在此层
   - **domain 实体/领域服务**：纯业务规则，零框架依赖
   - **infrastructure**：仓储实现、Mapper、外部适配
4. **领域规则下沉**：业务不变式（如"储值余额不得为负""预约时间不得早于当前"）写成领域实体的方法或值对象，放在 `domain/`。
5. **生成迁移脚本**：`backend/src/main/resources/db/migration/V{版本}__{描述}.sql`，命名见 §4.6。
6. **生成单测**：`<Entity>ApplicationServiceTest.java`，覆盖正常流程 + 边界 + 异常，≥3 用例。
7. **跑校验**：`python scripts/check-layering.py backend/src/main/java`，有错先修再继续。
8. **缓存/消息接入**（如涉及）：按 §4.5 的模式接入，禁止在 Controller 里直接操作 Redis/MQ。
9. **更新 OpenAPI**：回填实际实现路径与响应示例。

## 4. 本项目强制约束（违反即为错误）

### 4.1 分层职责与依赖方向

依赖方向 **单向**：`controller → application → domain`，`infrastructure → domain`，永不可逆。

| 层 | 可以做 | 禁止做 |
|---|---|---|
| `controller` | 参数校验（`@Valid`）、调用 ApplicationService、返回 `Result<T>` | 写业务逻辑；直接调 Repository；直接操作 Redis/MQ；写 `@Transactional` |
| `application` | 用例编排、事务边界、调用领域对象与仓储接口、发消息 | 写 `@RestController`；处理 HTTP 细节 |
| `domain` | 实体、值对象、领域服务、仓储**接口**、业务不变式 | 引入任何框架（`org.springframework.*` / `com.baomidou.*` / `javax/jakarta.servlet.*` / `com.rabbitmq.*` / `org.apache.ibatis.*`）；直接访问数据库 |
| `infrastructure` | 仓储实现、MyBatis Mapper、Redis/MQ 适配 | 反向依赖 `application`；承载业务规则 |

### 4.2 命名与编码规范（=`开发架构视图 V7`）

- 类：`XxxController` / `XxxApplicationService` / `Xxx`(实体) / `XxxRepository`(+`Impl`) / `XxxRequest` `XxxResponse`(DTO)
- 领域实体字段用**业务语义命名**，不用 `status1/flagA`；状态用**枚举**而非魔法数字
- 异常：业务异常一律 `throw new BizException(错误码, 消息)`，由 `GlobalExceptionHandler` 统一转 `Result`；**不捕获后静默**
- 日志：`@Slf4j`，关键节点打 info，异常打 error 带堆栈；**禁止 `System.out.println`**；**禁止打印密码/手机号/身份证**（脱敏）
- 金额：`BigDecimal`（禁止 `double`/`float`）；时间：`LocalDateTime`（禁止 `Date`）；主键：`Long`（禁止 `int`）
- 查询：**一律分页**（`PageQuery`），禁止无条件全表扫描
- 常量：魔法值必须提取为常量或枚举
- 每个 `public` 方法配 Javadoc（说明职责、参数、返回、抛出的业务异常）

### 4.3 统一响应契约

```java
// 所有 controller 方法返回此结构
public record Result<T>(int code, String message, T data) {
    public static <T> Result<T> ok(T data) { return new Result<>(0, "success", data); }
    public static <T> Result<T> fail(int code, String msg) { return new Result<>(code, msg, null); }
}
```
统一响应结构只在 `common/result/Result.java` 定义一次，各模块复用。

### 4.4 核心业务对象与状态机（=`运行视图 R4` / 复杂度 C2）

**预约（Appointment）状态机**——6 个状态，必须按此实现，不得自创状态：

```
待确认(PENDING) → 已确认(CONFIRMED) → 服务中(IN_SERVICE) → 已完成(COMPLETED)
      │                  │
      ↓                  ↓
   已取消(CANCELED)   已爽约(NO_SHOW)
```

| 当前状态 | 允许的下一状态 |
|---|---|
| `PENDING` | `CONFIRMED`、`CANCELED` |
| `CONFIRMED` | `IN_SERVICE`、`CANCELED`、`NO_SHOW` |
| `IN_SERVICE` | `COMPLETED` |
| `COMPLETED` / `CANCELED` / `NO_SHOW` | （终态，不可再流转） |

- 一切状态变更必须经领域方法（如 `appointment.confirm()`），非法迁移抛 `BizException`（HTTP 409），禁止在 Service 里裸改 `status` 字段
- **`REFUNDED`（已退款）不是预约状态**，而是 `payment_order.status` 的取值（`CREATED/PAID/REFUNDING/REFUNDED/FAILED`）
  - 理由：退款是**支付单**的生命周期，与预约生命周期正交。若把退款塞进预约状态，则「已取消但未退款」与「已取消已退款」会挤在同一字段而丢失信息，且取消与退款存在时间差（退款异步完成），无法用单一状态表达
  - 反例（禁止）：`appointment.setStatus("REFUNDED")`、在预约表加 `refunded` 布尔字段代替支付单状态

**会员储值（MemberBalance）不变式**：余额不得为负；扣减与消费流水必须在同一事务；退费需校验原消费存在。

**排队（QueueTicket）**：同一技师同一**日期**的有效候客号唯一（唯一约束兜底，索引必须含日期维度——序号按日重置时不含日期会跨日撞号，V9 实战教训）。

### 4.5 并发 / 异步 / 缓存模式（=`运行视图 R5/R7`）

- **防重复预约**：Redis 分布式锁（key=`lock:slot:{barberId}:{bizDate}:{slotNo}`，TTL 10s，**成功后于事务提交后释放**，异常路径立即释放）+ 唯一约束 `uk_active_slot` 兜底（生成列 `active_slot_key`：仅活跃状态非空，终态/软删为 NULL——终态预约时段自动释放；MySQL 无部分唯一索引，用生成列模拟），冲突转 `BizException`（HTTP 409）。二者缺一不可，理由见 ADR-004
- **并发扣储值（R-3）**：`UPDATE ... SET balance = balance - ? WHERE id = ? AND balance >= ? AND version = ?`（**原子条件更新 + 乐观锁**，不先查后改）。`affected = 0` 时必须**重读区分两种失败**：余额真的不足 → 业务异常（2002，**不重试**）；余额仍充足 → 纯 version 冲突 → **重试**（上限 5 次 + 抖动退避 `10ms × n + random(20)`）。只重试冲突、不重试业务失败，用内部信号异常（如 `VersionConflict`）与 `BizException` 区分
- **乐观锁重试的隔离级别前提（V9/member 两次踩坑）**：凡「读-改-原子写 + 冲突重试」的方法必须 `@Transactional(isolation = READ_COMMITTED)`。MySQL 默认 REPEATABLE READ 下同一事务内第二次 `SELECT` 走首次快照，重读永远拿到**旧 version**，重试形同虚设——表现为「加了重试但并发成功率毫无改善」
- **幂等**：对外写接口带 `requestId`，落幂等表；重复请求返回首次结果
- **异步**：发消息用 `RabbitTemplate`，**只在 application 层**；消费者幂等 + 死信队列；消费失败重试 ≤3 次后入 DLQ
- **缓存**：报表类查询走 Redis（key 带租户/门店维度），设置 TTL，写操作后主动失效；**禁止缓存与库不一致时不处理**
- **缓存三防必须齐全**（ADR-007，见 `common/cache/CacheService.java`）：穿透→空值哨兵 `__NULL__`（TTL 60s）；击穿→重建锁 `lock:rebuild:*`（未抢到锁的线程短暂等待后重读）；雪崩→TTL 抖动。Redis 异常一律降级回源，**绝不把缓存异常抛给业务**
- **预计算类任务必须幂等**：唯一键 + `ON DUPLICATE KEY UPDATE`，且算完要**主动失效相关缓存**（否则看板停在旧数据）。若唯一键含可空列，必须用**生成列把 NULL 编码**（如 `IF(barber_id IS NULL,'S',barber_id)`）——MySQL 唯一索引允许多个 NULL，直接建复合唯一索引会攒出重复行（V12 实战教训）

### 4.6 数据库迁移

- Flyway 脚本：`V{版本}__{snake_case描述}.sql`，例 `V12__create_appointment.sql`
- 版本号全局递增、不跳号；已执行脚本**禁止修改**，只能追加新脚本
- 表名格式 `t_{模块缩写}_{业务名单数 snake_case}`，必有 `id BIGINT PK`、`created_at`、`updated_at`、`deleted TINYINT`（逻辑删除）
- **模块缩写前缀表**（与《数据架构视图》§4.2 数据字典逐字一致，改动需同步两边）：

  | 模块 | 前缀 | 示例表名 |
  |---|---|---|
  | appointment | `t_apt_` | `t_apt_appointment`、`t_apt_payment_order` |
  | member | `t_mbr_` | `t_mbr_member`、`t_mbr_balance_log`、`t_mbr_point_log` |
  | barber | `t_bar_` | `t_bar_barber`、`t_bar_schedule` |
  | store | `t_store_` | `t_store_store` |
  | service | `t_sv_` | `t_sv_service_item`、`t_sv_category`（**实际落地前缀**，与早期文档写的 `t_svc_` 不同，以代码为准） |
  | queue | `t_que_` | `t_que_ticket` |
  | report | `t_rpt_` | `t_rpt_daily` |
  | 系统 | `t_sys_` | `t_sys_user`、`t_sys_role` |
  | 运维 | — | `mq_message`（本地消息表，无前缀） |

- 金额列 `DECIMAL(12,2)`（禁止 `FLOAT`/`DOUBLE`）；时间列 `DATETIME`
- 状态列用 `TINYINT` 并**加 COMMENT 注明每个取值含义**；领域层用枚举映射，API 对外暴露字符串（如 `"PENDING"`）
- 唯一约束是并发正确性的最后防线，且必须用**生成列模拟部分唯一索引**（V10 实战教训：裸 `(barber_id, biz_date, slot_no, deleted)` 会让终态预约永久占用时段，与「终态不占用」的业务规则矛盾）：

  ```sql
  -- 仅活跃行（状态码 0/1/2 且未软删）生成非空键值参与唯一约束；
  -- 终态/软删行键值为 NULL（MySQL 唯一索引不约束 NULL），时段自动释放、可被重约
  ADD COLUMN active_slot_key VARCHAR(80) GENERATED ALWAYS AS (
    IF(status IN (0,1,2) AND deleted = 0,
       CONCAT(barber_id,'|',biz_date,'|',slot_no), NULL)) STORED;
  ADD UNIQUE KEY uk_active_slot (active_slot_key);
  ```

## 5. 输出物清单

- `controller/<Entity>Controller.java`
- `application/<Entity>ApplicationService.java`
- `domain/<Entity>.java`（+ 值对象/枚举，如 `AppointmentStatus.java`）
- `domain/<Entity>Repository.java`（接口）+ `infrastructure/persistence/<Entity>RepositoryImpl.java`（实现）
- `dto/<Entity>Request.java` / `<Entity>Response.java`
- `backend/src/main/resources/db/migration/V{n}__{desc}.sql`
- `src/test/java/.../<Entity>ApplicationServiceTest.java`
- `docs/api/openapi.yaml` 增量片段

## 6. 自检清单

- [ ] 已跑 `python scripts/check-layering.py backend/src/main/java` 且通过
- [ ] `domain/` 下无任何框架 import
- [ ] Controller 内无业务逻辑、无 Repository 调用、无 `@Transactional`
- [ ] `@Transactional` 仅出现在 `application` 层 public 方法
- [ ] 对外接口均返回 `Result<T>`
- [ ] 金额用 `BigDecimal`、时间用 `LocalDateTime`、主键用 `Long`
- [ ] 状态变更一律走领域方法，非法迁移被拦截（有对应单测）
- [ ] 查询均分页；无魔法值；每个 public 方法有 Javadoc
- [ ] 无明文密钥；日志无敏感信息
- [ ] 单测 ≥3 个用例且通过

## 7. 常见错误与反例

**错误 1：Controller 写业务逻辑并直连 Repository**
```java
// ❌ 错误
@PostMapping("/appointment")
public Result<Long> create(@RequestBody AppointmentReq req) {
    if (req.getStartTime().isBefore(LocalDateTime.now()))
        throw new BizException("时间非法");
    Appointment a = appointmentRepository.save(convert(req)); // 直接调 Repository
    return Result.ok(a.getId());
}
```
```java
// ✅ 正确
@PostMapping
public Result<Long> create(@Valid @RequestBody AppointmentRequest req) {
    return Result.ok(appointmentApplicationService.create(req));
}
```
规则应下沉到领域层/应用层，Controller 只做校验与路由。

**错误 2：事务标注在 Repository / Controller**
```java
// ❌ 事务散落在仓储实现里, 用例跨多仓储时无法保证原子性
@Transactional public Appointment save(Appointment a) {...}
// ✅ 事务与应用层用例对齐
@Transactional public Long create(AppointmentRequest req) {...}
```

**错误 3：domain 层引入框架**
```java
// ❌ 领域实体 import 了 Spring, 无法脱离容器单测
import org.springframework.stereotype.Component;
// ✅ 领域层纯净, 框架只出现在 application / infrastructure
```

**错误 4：状态靠 Service 裸改字段**
```java
// ❌ 绕过状态机, 非法迁移无法拦截, 也无法被测
appointment.setStatus(AppointmentStatus.COMPLETED);
// ✅ 经领域方法, 内含合法迁移校验
appointment.complete();
```

**错误 5：并发扣储值不加锁**
```java
// ❌ 读-改-写非原子, 高并发下余额超扣
BigDecimal b = member.getBalance().subtract(amount);
member.setBalance(b);
// ✅ 乐观锁/分布式锁 + 余额非负校验, 见 §4.5
```

**错误 6：金额用 double / 时间用 Date**
```java
// ❌ double 精度丢失
private double amount;
// ✅
private BigDecimal amount;
```
