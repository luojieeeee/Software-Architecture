# 附录 B / C / D：图例约定 · 代码索引 · 参考文献

---

## 附录 B：图例与建模约定

### B.1 建模语言与工具

| 项 | 约定 |
|---|---|
| 建模语言 | **UML 2.5**（类图、时序图、状态机图、组件图）+ **C4 模型**（系统上下文 / 容器 / 组件） |
| 绘图工具 | **Mermaid**（全文统一，源码即图，可版本化管理，无需二进制图文件） |
| 架构风格 | 模块化单体 + DDD-lite（聚合根 / 值对象 / 领域服务，不做完整战术建模） |

### B.2 图形约定

| 图形元素 | 含义 |
|---|---|
| **实线箭头 `→`** | 同步调用 / 编译期依赖 |
| **虚线箭头 `-.->`** | 异步消息 / 运行时依赖 |
| **`{{...}}` 六边形** | 消息交换机（Exchange） |
| **`[[...]]` 子程序形** | 消息队列 / 中间件 |
| **`[(...)]` 圆柱** | 数据库 / 数据卷 |
| **`subgraph`** | 部署边界 / 网络域 / 限界上下文 |
| `alt / else / end` | 时序图分支 |
| `Note over` | 补充说明 |
| 橙色 `#FF6B35` | 本项目核心组件 / 关键决策点 |
| 蓝色 `#DBEAFE` | 数据存储 / 中间件 |
| 绿色 `#DCFCE7` | 成功状态 / 目标态 |
| 红色 `#FEE2E2` | 失败路径 / 异常 / 死信 |

### B.3 命名约定

| 对象 | 规范 | 示例 |
|---|---|---|
| 数据库表 | `t_<模块缩写>_<业务名>` | `t_apt_appointment`、`t_mbr_member` |
| 模块缩写 | apt / bar / mbr / que / svc / rpt / sto | — |
| Java 包 | `com.jianai.<module>.<layer>` | `com.jianai.appointment.domain` |
| Redis Key | `jianai:<域>:<标识>` | `jianai:store:12` |
| 分布式锁 | `jianai:lock:slot:{store}:{barber}:{date}:{slot}` | 见 §6.6.2 |
| RabbitMQ 交换机 | `jianai.topic` | — |
| 队列 | `jianai.queue.<域>.<动作>` | `jianai.queue.payment.refund` |
| 需求编号 | `FR-NN` / `NFR-NN` | `FR-07`、`NFR-03` |
| 决策编号 | `ADR-NNN` | `ADR-004` |
| 风险编号 | `R-NN` | `R-11` |

### B.4 图清单索引（全文 30 张图）

| 图 | 类型 | 所在章节 |
|---|---|---|
| 系统上下文图 | C4-Context | §2.3 |
| 功能结构图 | 树形 | §3.1 |
| 容器划分图 | C4-Container | §3.2 |
| 四层依赖图 | 组件 | §3.3.1 |
| 权限落点图 | 组件 | §3.3.4 |
| 预约聚合类图 | 类图 | §3.4.2 |
| 跨模块引用类图 | 类图 | §3.4.3 |
| 创建预约时序图 | 时序 | §3.6 场景一 |
| 到店入队时序图 | 时序 | §3.6 场景二 |
| 取消退款时序图 | 时序 | §3.6 场景三 |
| ER 图 | ER | §4.1 |
| 防超卖三层保障图 | 流程 | §4.6.1 |
| 数据流转图 | 流程 | §4.5 |
| 模块依赖图 | 组件 | §5.3 |
| CI 流水线 | 流程 | §5.6.2 |
| **进程与部署关系图** | 部署 | §6.1.2 |
| **线程占用甘特图** | 时序 | §6.2.2 |
| **并发抢锁时序图** | 时序 | §6.3-R1 |
| **缓存回源时序图** | 时序 | §6.3-R2 |
| **消息可靠投递时序图** | 时序 | §6.3-R3 |
| **支付回调时序图** | 时序 | §6.3-R4 |
| 预约状态机 | 状态 | §6.4.1 |
| 排队号状态机 | 状态 | §6.4.2 |
| 支付单状态机 | 状态 | §6.4.3 |
| MQ 拓扑图 | 组件 | §6.5.1 |
| 幂等处理流程图 | 流程 | §6.5.3 |
| **部署拓扑图** | 部署 | §7.3 |
| **扩展形态对比图** | 部署 | §7.2.3 |
| **部署启动时序图** | 时序 | §7.8 |

---

## 附录 C：核心代码索引

> **用途**：答辩「代码走查」环节的索引，证明**文档描述的元素在代码中真实存在且位置明确**。
> MVP 阶段（store → barber → appointment 纵切）完成后逐项回填 ✅。

### C.1 架构元素索引

| 架构元素 | 代码位置 | 说明 | 状态 |
|---|---|---|---|
| 分层边界（Controller） | `.../{module}/controller/` | 仅做参数校验与鉴权注解 | ✅ appointment / queue 已落地 |
| 分层边界（Application） | `.../{module}/application/` | 编排、事务、MQ、数据级过滤 | ✅ appointment / queue 已落地 |
| 分层边界（Domain） | `.../{module}/domain/` | 聚合根、仓储接口、领域事件 | ✅ appointment / queue 已落地 |
| 分层边界（Infrastructure） | `.../{module}/infrastructure/` | 仓储实现、PO、Mapper、外部适配 | ✅ appointment / queue 已落地 |
| **领域模型（预约聚合根）** | `.../appointment/domain/Appointment.java` | 状态机内聚，`version` 乐观锁 | ✅ 已实现 |
| **领域模型（会员聚合根）** | `.../member/domain/Member.java` | 余额/积分不变式集中地；`giftFor` 服务端算赠款 | ✅ 已实现（域单测 23 条） |
| 储值流水 / 积分流水 | `.../member/domain/BalanceLog.java`、`PointLog.java` | 流水即事实来源，汇总出原子 SQL 增量 | ✅ 已实现 |
| **R-3 并发扣减重试** | `.../member/application/MemberApplicationService.java#withConflictRetry` | version 冲突重试 5 次 + 抖动退避；只重试冲突，业务失败不重试 | ✅ 已实现（10 并发 10/10） |
| 值对象 Money | `.../common/domain/Money.java` | `DECIMAL(12,2)` 金额封装 | ⬜ 待开发 |
| **状态机实现** | `.../appointment/domain/AppointmentStatus.java` | 6 态枚举 + 迁移合法性矩阵 | ✅ 已实现（单测 8 条） |
| 排队状态机 | `.../queue/domain/QueueStatus.java` | 5 态枚举 + skip 计数规则 | ✅ 已实现 |
| **分布式锁实现** | `.../appointment/infrastructure/lock/RedisSlotLock.java` | Redisson + Lua 释放；`LocalSlotLock` 降级实现 | ✅ 已实现 |
| **本地消息表 Relay** | `.../common/mq/MessageRelayJob.java` | 每 5s 扫描投递（J3） | ✅ 已实现 |
| 消息生产者 | `.../common/mq/MessagePublisher.java` | 与业务同事务写 `t_mq_message` | ✅ 已实现 |
| 消息消费者 | `jianai-queue/.../messaging/QueueCheckedInListener.java` | 手动 ACK + 业务键幂等 + 失败转 DLQ | ✅ 已实现 |
| 消费端幂等 | `.../queue/application/QueueApplicationService.java#checkinFromEvent` | 按 `appointment_no` 唯一索引去重（业务键而非 msg_id） | ✅ 已实现 |
| **缓存实现** | `.../common/cache/CacheService.java` | Cache-Aside + 三防（空值哨兵 `__NULL__` / 重建锁 `lock:rebuild:*` / TTL 抖动）；Redis 异常降级回源；`jianai.cache.enabled=false` 全量回源 | ✅ 已实现（V9 验证项已通过） |
| **日报预计算（J4）** | `.../report/job/ReportDailyJob.java` | 每日 02:00（`jianai.job.report-daily.cron`），异常吞掉不影响其他任务 | ✅ 已实现 |
| 报表只读模型与统计口径 | `.../report/domain/ReportDaily.java`、`DashboardSummary.java`、`ReportCriteria.java` | 口径集中定义（完成=3 计营收、爽约=5 计爽约、取消不计） | ✅ 已实现（域单测 20 条） |
| **JWT 认证** | `jianai-app/.../app/security/JwtAuthenticationFilter.java` | 解析 → 加载权限 → 注入上下文 | ✅ 已实现 |
| **数据级权限（RBAC③）** | `.../{module}/application/*ApplicationService#assertXxxScope` | 应用服务层按 JWT 角色强制改写查询条件（店长限本店 / 技师限本人 / 顾客限本人会员） | ✅ appointment / queue / **member** 已落地 |
| MyBatis 数据级拦截器 | `.../common/security/DataScopeInterceptor.java` | 原设计「第四层防线」 | ⬜ 未实现（③层已在应用服务满足 NFR-07，列为演进项） |
| 统一返回体 | `.../common/result/Result.java` | `Result<T>` 封装 | ✅ 已实现 |
| 全局异常处理 | `.../common/exception/GlobalExceptionHandler.java` | `BizException` → 业务码 | ✅ 已实现 |
| Flyway 迁移脚本 | `jianai-app/src/main/resources/db/migration/V1–V23` | 29 张应用表、1 个会员查询视图、预约并发约束、运营流水与验证码凭证 | ✅ 已交付 |
| 分层校验脚本 | `02-开发Skill/module-generator/scripts/check-layering.py` | R1–R6 规则 | ✅ 已交付 |
| 结构校验脚本 | `02-开发Skill/project-scaffold/scripts/check-structure.py` | 含明文密钥扫描 | ✅ 已交付 |
| 模块生成脚本 | `02-开发Skill/project-scaffold/scripts/init-module.sh` | 四层目录一键生成 | ✅ 已交付 |
| 文档同步脚本 | `02-开发Skill/arch-doc-sync/scripts/` | 5 个扫描脚本 | ✅ 已交付 |

### C.2 关键实现片段索引（MVP 完成后回填行号）

| 片段 | 位置 | 对应文档 |
|---|---|---|
| 唯一索引 `uk_active_slot`（生成列，V10） | `V10__appointment_active_slot_key.sql` | §4.6.1 / §6.6.3 |
| 乐观锁更新 SQL | `AppointmentMapper.xml` | §6.6.3 |
| 余额原子扣减 SQL | `jianai-member/.../persistence/MemberMapper.java#atomicConsume`（注解式 SQL） | §6.6.3 R-3 |
| 会员表与权限播种 | `V11__member_tables_and_perms.sql` | §4.5 / §5.9 |
| Lua 释放锁脚本 | `RedisSlotLock.java` | §6.6.2 |
| 空值哨兵 + 重建锁 | `CacheService.java#rebuild / #tryLock` | §6.3-R2 |
| 日报幂等 upsert + 生成列唯一键 | `V12__report_daily_table_and_perms.sql`（`uk_rpt_row_key`） | §4.7 / §6.7-J4 |
| 服务分类表补建 | `V13__service_category_table.sql` | §4.5（V1 遗漏修复） |
| 本地消息表投递 SQL | `MqMessageMapper.java#selectDueMessages/markSent/markRetry` | §6.5 / J3 |
| 消费端幂等（业务键） | `QueueApplicationService#checkinFromEvent` | §6.5.3 |

> **回填机制**：上述索引由 Skill ③ `jianai-arch-doc-sync` 的 `scan-structure.py` / `scan-api.py` / `scan-deps.py` 在每次迭代后自动重扫更新，避免手工维护漂移（§5.10.2）。

---

## 附录 D：参考文献

> 共 **16 篇**：英文 **11 篇**（≥2 ✅），近三年（2024–2026）**8 篇**（≥4 ✅）。

### D.1 架构理论

1. Bass L, Clements P, Kazman R. *Software Architecture in Practice* (3rd ed). Addison-Wesley, 2012.（英文）
2. Kruchten P. The 4+1 View Model of Architecture. *IEEE Software*, 1995, 12(6): 42–50.（英文）
3. Richards M, Ford N. *Fundamentals of Software Architecture: An Engineering Approach*. O'Reilly Media, 2020.（英文）
4. Evans E. *Domain-Driven Design: Tackling Complexity in the Heart of Software*. Addison-Wesley, 2003.（英文）
5. Vernon V. *Implementing Domain-Driven Design*. Addison-Wesley, 2013.（英文）
6. Fowler M. *Patterns of Enterprise Application Architecture*. Addison-Wesley, 2002.（英文）
7. Nygard M. *Release It! Design and Deploy Production-Ready Software* (2nd ed). Pragmatic Bookshelf, 2018.（英文）

### D.2 工程实践

8. 周志明. 《深入理解 Java 虚拟机：JVM 高级特性与最佳实践》（第 3 版）. 机械工业出版社, 2019.
9. 阿里巴巴集团. 《阿里巴巴 Java 开发手册（黄山版）》. 2022.
10. Spring. *Spring Boot Reference Documentation 3.2*. VMware, 2024.（英文，**近三年**）
11. Spring. *Spring Security Reference — OAuth2 Resource Server & JWT*. VMware, 2024.（英文，**近三年**）
12. Oracle. *MySQL 8.0 Reference Manual — InnoDB Locking and Transaction Model*. 2024.（英文，**近三年**）
13. Redisson. *Distributed Locks and Synchronizers — Official Documentation*. 2024.（英文，**近三年**）
14. Broadcom/VMware. *RabbitMQ Reliability Guide — Publisher Confirms, Dead Lettering*. 2024.（英文，**近三年**）
15. Docker Inc. *Compose Specification*. 2024.（英文，**近三年**）
16. Redgate. *Flyway Documentation — Database Migrations*. 2024.（英文，**近三年**）

### D.3 文献与设计的对应关系

| 文献 | 支撑的本设计内容 |
|---|---|
| [1][2][3] | 五视图法的选取与视图划分依据、质量属性场景建模方法 |
| [4][5] | ADR-003 四层架构、聚合根内聚状态机、值对象 `Money` |
| [6] | ADR-008 ORM 选型、乐观锁与本地消息表模式 |
| [7] | §6.8 容错与降级开关设计 |
| [8] | §6.2 线程池与连接池参数（200:20）推导 |
| [9] | §5.7 编码规范（命名、异常、日志） |
| [10][11] | ADR-001 框架选型、ADR-006 JWT + RBAC 实现 |
| [12] | §4.6.1 唯一索引兜底、§6.6.3 原子条件更新 SQL |
| [13] | ADR-004 Redisson 分布式锁、Watchdog 续期、Lua 释放 |
| [14] | ADR-005 本地消息表、确认机制、死信队列 |
| [15] | §7.4 Docker Compose 编排、健康检查与依赖顺序 |
| [16] | ADR-008 Flyway 版本化迁移 |
