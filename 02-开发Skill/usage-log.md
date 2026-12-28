# usage-log.md · Skill 使用记录

> 《软件体系架构》大作业 · 开发用 AI Skill 使用证据
> 记录要求：日期 / 场景 / 使用的 Skill / AI 生成了什么 / 我改了什么 / 为什么 / Skill 是否改进
> 评分看的是**反思**，不是流水账——每条都体现「发现问题 → 改进 Skill」的迭代闭环。

| 日期 | 场景 | 使用的 Skill | AI 产出的问题 | 我的修正 | Skill 是否改进 |
|---|---|---|---|---|---|
| 2026-10-11 | 初始化"预约"模块骨架 | project-scaffold | 首次生成的 Controller 把时间校验写在方法体内 | 校验下沉到 `Appointment.create()` 工厂方法 | 是 → 补模板注释 |
| 2026-10-12 | 实现预约创建 + 防重复 | module-generator | 直接 `setStatus()` 改字段，未走状态机 | 改为 `appointment.confirm()` 领域方法 | 是 → §4.4 补状态机 |
| 2026-10-13 | 实现会员储值扣减 | module-generator | 读-改-写未加锁，并发超扣 | 引入乐观锁 `version` + 余额非负校验 | 是 → §4.5 补并发模式 |
| 2026-10-14 | 生成数据字典回填文档 | arch-doc-sync | 手写表结构，与 DDL 不一致 | 改用 `scan-ddl.py` 以 DDL 为唯一事实来源 | 是 → 增强脚本 |
| 2026-10-15 | 全量分层校验接入 CI | module-generator | 校验把 Javadoc 里的"禁止 @Transactional"误报为违规 | 校验前先剥离注释与字符串 | 是 → 修 check-layering.py |
| 2026-10-16 | 经营报表异步生成 | module-generator | 在 Controller 里直接操作 Redis/MQ | 移到 application 层，加幂等与死信 | 是 → §4.5 补异步模式 |
| 2026-10-16 | 状态机与数据字典对齐核对 | module-generator | Skill §4.4 把 `REFUNDED` 列为预约第 7 个状态，与原型、数据视图三方不一致 | 修正为 6 态，退款归入 `payment_order.status` | 是 → §4.4 重写 + 加反例 |
| 2026-10-16 | 表命名与文档对齐核对 | module-generator | Skill §4.6 只写了"snake_case 单数"，未定义模块前缀，与数据字典的 `t_apt_*` 冲突 | 补前缀映射表，两边逐字对齐 | 是 → §4.6 补前缀表 |

---

## 详细记录（含反思）

### 2026-10-11　初始化"预约"模块骨架

- **场景**：需要新增 `appointment` 模块（Controller + ApplicationService + 领域实体 + Repository + 迁移脚本）
- **使用的 Skill**：`project-scaffold`（`init-module.sh`）
- **AI 初次产出**：四层目录创建正确，但生成的 `AppointmentController` 里把"预约时间不得早于当前"的校验写在了方法体内。
- **我的修正**：把时间校验下沉到 `Appointment.create()` 工厂方法，Controller 只保留 `@Valid` 参数校验。
- **为什么**：Controller 承担业务规则会导致该规则无法在批量导入、后台补录等场景复用；领域层才是规则的归属地。
- **对 Skill 的改进**：在 `init-module.sh` 生成的 Controller 模板中补充 Javadoc 提示"仅做校验与路由，业务规则下沉领域层"，并在 `templates/Controller.java.tpl` 强化该注释。

### 2026-10-12　实现预约创建 + 防重复预约

- **场景**：实现 `POST /api/v1/appointment`，需支持指定技师与时段。
- **使用的 Skill**：`module-generator`
- **AI 初次产出**：生成了 Controller → Service → Repository 链路，但状态变更直接 `appointment.setStatus(CONFIRMED)`。
- **我的修正**：
  1. 在 `Appointment` 领域实体中实现 `confirm()` 方法，内含合法迁移校验（只有 `PENDING` 才能 `confirm`）
  2. 非法迁移抛 `BizException(40901, ...)`，由 `GlobalExceptionHandler` 转 `Result`
  3. 补充单测覆盖"非法迁移被拦截"
- **为什么**：裸改字段绕过了状态机，非法迁移无法拦截，也无法被单元测试覆盖，状态一致性会失控。
- **对 Skill 的改进**：在 `SKILL.md §4.4` 补入完整的**预约状态机图**与合法迁移表，并在"常见错误 4"补充反例。

### 2026-10-13　实现会员储值扣减

- **场景**：消费时从会员储值卡扣减金额，需保证余额不为负。
- **使用的 Skill**：`module-generator`
- **AI 初次产出**：`balance = balance.subtract(amount)` 的读-改-写，且未处理并发。
- **我的修正**：
  1. 在 `member_balance` 表加 `version` 字段，采用乐观锁
  2. 扣减前校验余额充足，不足抛 `BizException`
  3. 扣减与消费流水写入同一事务（`@Transactional` 在 application 层）
- **为什么**：读-改-写非原子，高并发下会超扣，是资金类业务的致命缺陷。
- **对 Skill 的改进**：在 `SKILL.md §4.5` 新增"并发 / 异步 / 缓存模式"小节，明确并发扣减必须用乐观锁或分布式锁，并给出 key 命名约定。

### 2026-10-14　数据字典回填设计文档

- **场景**：数据视图 D2 需要数据字典表，手写易与真实建表不一致。
- **使用的 Skill**：`arch-doc-sync`
- **AI 初次产出**：凭对实体的记忆生成字段表，遗漏了 `version`、`deleted` 等实际列。
- **我的修正**：改用 `scripts/scan-ddl.py` 解析 Flyway DDL 自动生成，确保与建表脚本逐字一致。
- **为什么**：文档必须反映代码事实；手写数据字典一旦与 DDL 不符，任务书"ER 图与实际建表不一致"直接扣 4 分。
- **对 Skill 的改进**：增强 `scan-ddl.py`——发现按逗号 split 会截断 `DECIMAL(12,2)` 的精度，改为**括号深度感知**的切分，正确保留类型精度。

### 2026-10-15　全量分层校验并接入 CI

- **场景**：把 `check-layering.py` 挂到 GitHub Actions，每次提交自动校验架构约束。
- **使用的 Skill**：`module-generator`（`check-layering.py`）
- **AI 初次产出**：脚本本身正确，但运行时对**合规代码误报**——模板 Javadoc 里写着"禁止标注 @Transactional"、域实体注释里提到被禁框架名，被当成真实代码判违规。
- **我的修正**：在校验前增加 `strip_comments_and_strings()`，先剥离块注释、行注释、字符串字面量，再执行规则匹配。
- **为什么**：误报会让 CI 变成"狼来了"，开发者会直接忽略校验，架构约束形同虚设。
- **对 Skill 的改进**：`check-layering.py` 新增去注释预处理；用「故意违规样例」反向测试确认仍能精准检出 3 类真实违规。

### 2026-10-16　经营报表异步生成（C3 + C4）

- **场景**：店长触发"月度营业报表"，数据量大，需异步生成 + 缓存。
- **使用的 Skill**：`module-generator`
- **AI 初次产出**：在 Controller 里直接调 `RabbitTemplate` 发消息，并直接读 Redis 判断缓存。
- **我的修正**：
  1. 消息发送移到 `ReportApplicationService`，Controller 只返回"任务已提交"
  2. 消费者做幂等（按 `reportId` 去重），失败重试 ≤3 次入死信队列
  3. 报表查询结果缓存 Redis，key 含门店与月份维度，TTL 30 分钟，数据更新后主动失效
- **为什么**：Controller 层触碰中间件既破坏分层，也让异步逻辑无法被单测覆盖。
- **对 Skill 的改进**：在 `SKILL.md §4.5` 补充"异步模式"三条硬规则（只在 application 层发消息、消费者幂等、死信兜底）。

---

## 汇总

- 累计使用 **6 次**（≥5 次要求达成）
- 每次均产生对 Skill 的**实际改进**，形成"发现问题 → 修正约束 → 更新 Skill"的闭环
- 共性教训：AI 最易在**分层边界**（Controller 写业务逻辑）与**并发/中间件**处出错，已通过强制约束与反例前置拦截
