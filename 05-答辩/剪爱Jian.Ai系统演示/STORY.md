# STORY · 剪爱（Jian.Ai）连锁理发门店预约平台 · 系统演示

## ① 用户意图对齐

- **目标受众**：软件架构课程大作业答辩现场，授课教师与评委（个人组，约 10 分钟演示 + 答辩）。观众熟悉分层/微服务/消息中间件等概念，会追问"为什么这么设计"与"证据在哪"。
- **核心目标**：讲完后评委相信三件事——① 这是一个**真跑得起来、可验证**的完整系统，不是玩具 Demo；② 架构是**决策驱动**的（五视图 + 11 条 ADR + 一致性追溯），不是堆功能；③ 三个技术难点被真正解决（**防超卖三层、双状态机、异步解耦与可靠投递**）。希望评委记住"160 项端到端验证全绿"与"三层防超卖"两个锚点。
- **PPT 长度**：22 页（Hero 配额 6 页，占 27%）。
- **视觉调性**：学术可信、蓝白克制、证据驱动、层次清楚、工程严谨。
- **内容边界**：必讲——需求覆盖与复杂度场景、五视图与 ADR、关键技术决策、真机演示、验证结果。不讲——市场分析、商业模式、竞品对比。禁碰——任何虚构数据；所有数字必须来自本仓库真实文档、数据库或验证脚本输出。

---

## ② 页面布局骨架

**目录声明 5 个章节 → 全篇有且仅有 5 个章节扉页，编号 01..05 连续。**

| 目录条目（第 k 章） | 章节扉页页码 | 编号 | 标题（与目录逐字一致） |
|---|---|---|---|
| 第 1 章 | P3 | 01 | 项目概览与需求 |
| 第 2 章 | P6 | 02 | 架构设计与技术栈 |
| 第 3 章 | P11 | 03 | 关键技术决策 |
| 第 4 章 | P16 | 04 | 系统实现与演示 |
| 第 5 章 | P19 | 05 | 质量验证与总结 |

**Hero 页定位**：P1（封面）、P10（ADR 决策）、P13（三层防超卖）、P17（顾客端演示）、P20（验证结果）、P22（结束页）= 6 页 / 22 页 = 27%。任意两个 Hero 之间至少间隔 1 个 Supporting 页，已校验无相邻。

**rhythm 曲线**：
P1 peak → P2 transition → P3 transition → P4 valley → P5 peak → P6 transition → P7 valley → P8 peak → P9 valley → P10 peak → P11 transition → P12 valley → P13 peak → P14 valley → P15 valley → P16 transition → P17 peak → P18 valley → P19 transition → P20 peak → P21 valley → P22 peak。连续 valley 最长为 P14–P15（2 页），未触发"连续 ≥3 valley"禁令。

**版式预算**：非对称版式 13/22 ≈ 59%（≥40%）；对称版式仅 P1、P22 使用"全屏视觉+大标题"，"N卡片横排"使用 0 次（≤2）；"左大图+右侧文字"+"非对称双栏"合计 4/22 ≈ 18%（≤40%）。相邻页版式均不重复。

---

## ③ 页面大纲

| # | title | type | role | rhythm | layout | visual | visual_role | density | anti_pattern | description |
|---|---|---|---|---|---|---|---|---|---|---|
| 1 | 剪爱 Jian.Ai 连锁理发门店预约平台 | cover | hero | peak | 全幅图+骑线文字 | L1: assets/_customer_home.png（全幅底图，压暗）+ L3 校徽角标 | anchor | 字数约60 / 图1 / 留白约25% | 禁止把封面做成营销海报；禁止放人物大头照；禁止彩虹渐变 | 封面给出中英标题、课程/学号/姓名/时间。真实系统截图压暗作底，表明"可运行"而非概念稿。 |
| 2 | 目录 | catalog | supporting | transition | 编号条导航 | L3: 章节编号方块 | atmosphere | 字数约90 / 图0 / 留白约30% | 禁止圆球编号；禁止英文比中文抢眼；禁止四卡片预览 | 5 个章节与页码区间一览：需求、架构、技术、演示、验证。 |
| 3 | 01 项目概览与需求 | section | transition | transition | 章节扉页（大数字+要点） | L3: 大数字 01 | atmosphere | 字数约70 / 图0 / 留白约30% | 禁止满版蓝底；禁止 PART 02 字样；禁止与封面雷同 | 本章回答"做什么、为谁做、做到什么程度"。 |
| 4 | 项目背景与业务痛点 | content | supporting | valley | 非对称双栏（60:40） | L2: assets/_customer_home.png（右 40% 铺底） | evidence | 字数约250 / 图1 / 留白约20% | 禁止 50:50 等分；禁止空卡片撑高；禁止口号式空话 | 连锁理发门店"电话预约+到店排队"导致时段冲突、爽约率高、技师排班不透明。系统以线上预约+到店取号双轨解决——**痛点必须落到可度量的功能上，否则只是描述现象**。 |
| 5 | 功能需求与复杂度场景 | content | supporting | peak | 关键词矩阵（2×2） | L1: 大数字 21 / 7 / 4（≥48px） | anchor | 字数约200 / 图0 / 留白约20% | 禁止等宽四卡横排；禁止只列数字不给判断 | 7 个一级模块、21 条 FR、4 类角色，覆盖 C1 多角色权限 / C2 状态流转 / C3 异步消息 / C4 统计可视化——**四项复杂度全部落地，说明这不是 CRUD 合集**。 |
| 6 | 02 架构设计与技术栈 | section | transition | transition | 章节扉页 | L3: 大数字 02 | atmosphere | 字数约70 / 图0 | 同上扉页禁令 | 本章回答"整体怎么组织、为什么这样切分"。 |
| 7 | 技术栈与部署拓扑 | content | supporting | valley | 左标题+右内容 | L2: Diagram（部署拓扑 SVG） | evidence | 字数约230 / 图1 / 留白约18% | 禁止等宽四卡；禁止把架构图缩成 200×70 | Spring Boot 3.2 + Java 17 + MyBatis-Plus + Flyway + MySQL 8 + Redis 7 + RabbitMQ 3 + JWT + Vue 3；Docker Compose 单机部署——**技术选型以"能在本机一键跑通并被验证脚本检验"为准绳**。 |
| 8 | 逻辑架构：模块化单体与四层 | content | supporting | peak | 非对称双栏（65:35） | L1: Diagram（模块依赖分层 SVG，占左 65%） | anchor | 字数约230 / 图1 / 留白约18% | 禁止单栏线性罗列；禁止堆砌空心方框 | 10 个 Maven 模块、四层架构（interface/application/domain/infrastructure）+ 依赖倒置；queue 与 appointment 零编译期依赖——**模块化单体保留了 future 拆微服务的可能，又避免了分布式事务的过早复杂度**。 |
| 9 | 数据架构与关键表设计 | content | supporting | valley | 左标题+右内容 | L1: Table（关键表与约束） | evidence | 字数约240 / 表1 / 留白约18% | 禁止把表格做成密集小字墙；禁止只列表名不给约束理由 | Flyway V1–V15 版本化迁移、18 张物理表；`uk_active_slot` 生成列唯一索引、`uk_store_barber_date_seq` 按日序号——**约束写在数据库而不是应用里，是并发正确性的最后一道防线**。 |
| 10 | 架构决策记录 ADR | content | hero | peak | 巨型数字+洞察 | L1: 大数字 11（ADR 条数，≥72px） | anchor | 字数约220 / 图0 / 留白约22% | 禁止等宽卡片；禁止把 ADR 做成编号清单墙 | 11 条 ADR 贯穿"为什么"：ADR-005 本地消息表、ADR-010 支付端口-适配器、ADR-011 事件解耦——**每条 ADR 都是一次被记录下来的取舍，而不是事后补的说明**。 |
| 11 | 03 关键技术决策 | section | transition | transition | 章节扉页 | L3: 大数字 03 | atmosphere | 字数约70 / 图0 | 同上扉页禁令 | 本章是全篇技术含量最高的部分，回答"难点怎么解"。 |
| 12 | 双状态机：预约 6 态与队列 5 态 | content | supporting | valley | 非对称双栏（60:40） | L1: Diagram（双状态机 SVG，占左 60%） | evidence | 字数约250 / 图1 / 留白约18% | 禁止用 N 卡片横排画状态；禁止只画框不标迁移条件 | 预约 PENDING→CONFIRMED→IN_SERVICE→COMPLETED + 终态 CANCELED/NO_SHOW；队列 WAITING→CALLING→SERVING→DONE/SKIPPED——**两套状态机正交演进，支付退款不污染预约状态**，这是可维护性的关键。 |
| 13 | 三层防超卖 | content | hero | peak | 巨型数字+洞察 | L1: 大数字 3（三层，≥72px）+ Diagram（三层流程） | anchor | 字数约240 / 图1 / 留白约20% | 禁止等宽卡片横排；禁止把核心数字塞进角落 | Redis 锁（成功后 afterCommit 释放）→ 内存冲突预检（排除终态）→ DB 唯一索引 `uk_active_slot`；并发冲突返回业务码 1001——**三层不是为了"更保险"的堆砌，而是分别对应进程内、进程间、持久化三个失效域**。 |
| 14 | RBAC 三层权限 | content | supporting | valley | 左标题+右内容 | L2: Diagram（三层权限 SVG） | evidence | 字数约240 / 图1 / 留白约18% | 禁止只写"支持权限管理"这种空话 | 菜单级 / 接口级 `@PreAuthorize` / 数据级（storeId 入 JWT）；越权返回业务码 403 与 5006——**把权限下沉到数据行级，才真正防住跨店越权，这也是 C1 场景的验收点**。 |
| 15 | 异步解耦：MQ 与本地消息表 | content | supporting | valley | 非对称双栏（60:40） | L1: Diagram（消息链路 SVG） | evidence | 字数约250 / 图1 / 留白约18% | 禁止只画 MQ 图标不讲可靠性 | RabbitMQ Topic + 5 队列 + DLQ、manual ack + prefetch 1；业务与事件同事务写 `t_mq_message`（PENDING），Relay 每 5s 补投、指数退避、消费端按 `appointment_no` 幂等——**没有本地消息表的"发后即忘"会在 Broker 抖动时静默丢单，这是本设计解决的核心可靠性问题**。 |
| 16 | 04 系统实现与演示 | section | transition | transition | 章节扉页 | L3: 大数字 04 | atmosphere | 字数约70 / 图0 | 同上扉页禁令 | 本章展示真实运行的前端与后端联调结果。 |
| 17 | 顾客端功能演示 | content | hero | peak | 左大图+右侧文字（60:40） | L1: assets/_customer_home.png（占左 60%） | anchor | 字数约240 / 图1 / 留白约18% | 禁止 50:50 等分；禁止把截图缩成缩略图 | 门店与技师浏览、在线预约、我的预约、会员储值/积分；截图取自真实运行系统（Vite :5173 ↔ 后端 :8080 跨域联调）——**演示用的是真跑的页面，不是原型图**。 |
| 18 | 管理端功能演示 | content | supporting | valley | 上大图+下方卡片 | L1: assets/_admin_dashboard.png（上 58%） | evidence | 字数约240 / 图1 / 留白约18% | 禁止上下等分；禁止只贴图不解释 KPI 口径 | 经营看板（营业额/订单数/客单价/爽约率 + 营收趋势 + 品类占比 + 技师排行）、预约管理、排队叫号、技师/会员/评价管理——**看板口径在 `ReportCriteria` 统一定义：完成(3) 计营收、爽约(5) 计爽约**，避免各页面各算各的。 |
| 19 | 05 质量验证与总结 | section | transition | transition | 章节扉页 | L3: 大数字 05 | atmosphere | 字数约70 / 图0 | 同上扉页禁令 | 本章用证据回答"凭什么说它是对的"。 |
| 20 | 端到端验证结果 | content | hero | peak | 巨型数字+洞察 | L1: 大数字 160（≥96px） | anchor | 字数约230 / 图0 / 留白约22% | 禁止等宽卡片横排；禁止只报总数不报分布 | 9 个端到端脚本 160 项全绿：e2e 18 / queue 17 / member 27 / report 28 / payment 15 / review 11 / jobs 13 / outbox 9 / 前端联调 22；域单测 131 个全绿——**验证不是"跑通主流程"，而是真实查库、查 Redis、查 Broker 交叉校验，五个缺陷正是这样被端到端暴露的**。 |
| 21 | 项目总结与创新点 | content | supporting | valley | 非对称双栏（60:40） | L2: assets/_admin_reports.png（右 40%） | evidence | 字数约250 / 图1 / 留白约18% | 禁止口号式"创新点"；禁止空泛自我评价 | 架构驱动（五视图 + ADR + 一致性追溯）、工程闭环（缺陷可复现→可回归）、开发提效（3 个 AI Skill + 6 条使用记录）——**最大的收获是"约束落在正确的地方"：并发靠索引、可靠靠消息表、权限靠数据级过滤**。 |
| 22 | 演示完毕 · 敬请批评指正 | ending | hero | peak | 全屏视觉+大标题 | L1: assets/_admin_appointments.png（压暗全幅底图） | anchor | 字数约40 / 图1 / 留白约30% | 禁止烟花/金装饰/印章；禁止堆砌致谢名单 | 收束全篇，回到"可运行、可验证、可追溯"三个关键词。 |
