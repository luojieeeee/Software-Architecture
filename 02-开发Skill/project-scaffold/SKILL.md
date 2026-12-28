---
name: jianai-project-scaffold
description: 在"剪爱"连锁理发门店预约平台（Spring Boot 3 + Vue 3 + MySQL + Redis + RabbitMQ）中初始化或校验工程脚手架与架构规范。当用户要求"初始化项目/搭建骨架/创建目录结构/新建模块目录"、"检查工程结构/脚手架是否规范"、"配置 dev/test/prod 环境"、生成 application.yml 或 docker-compose，或需要还原 backend/frontend 的标准目录与分层包结构时使用。产出严格遵循 com.jianai.{module}.{controller,application,domain,infrastructure} 四层包结构与分层依赖方向。
---

# 剪爱 · 项目脚手架与规范初始化

> 本项目代号 **剪爱（Jian.Ai）**：一个连锁理发门店的预约 / 会员 / 技师管理平台。
> 本 Skill 负责把"项目长什么样"这件事固化下来——目录结构、分层包、依赖清单、环境配置、规范门禁。
> 完成后你（AI）产出的任何代码，其所在目录、包名、配置文件都必须与本 Skill 描述一致。

## 1. 适用场景

- **首次初始化**：新同学 clone 仓库后需要一键还原完整工程骨架（backend + frontend）
- **新建模块目录**：新增一个一级功能模块时，创建其四层包目录与骨架文件
- **结构校验**：检查当前工程是否符合本项目目录与分层规范（可挂 CI）
- **环境配置**：生成 / 校验 `application-{dev,test,prod}.yml`、`.env.example`、`docker-compose.yml`
- **依赖治理**：生成或核对后端 `pom.xml` / 前端 `package.json` 的第三方依赖清单

**不适用**：在已有模块内新增单个接口（用 `jianai-module-generator`）；修改业务逻辑。

## 2. 前置条件

执行前必须确认（缺失则先向用户询问，**不得臆造**）：

1. 目标根路径（默认当前工作目录）
2. 项目 groupId / basePackage（本项目固定为 `com.jianai`，如冲突需用户确认）
3. 是否已存在 `backend/` `frontend/` 目录（存在则走"校验"分支，不覆盖）
4. 需要初始化的模块清单（见第 4 节的 7 个一级模块；可只初始化子集）
5. 环境变量取值：MySQL / Redis / RabbitMQ 连接信息（写入 `.env.example`，**不含真实密钥**）

## 3. 执行步骤

1. **判定分支**：检测目标根目录是否已存在 `backend/pom.xml`。
   - 不存在 → 执行"初始化"（步骤 2–7）
   - 已存在 → 执行"校验"（步骤 8），不覆盖任何已有文件
2. **建后端骨架**：运行 `bash scripts/init-module.sh <module-name> backend`（可为多模块循环调用），脚本产出标准四层包目录 + 占位文件。
3. **建前端骨架**：按第 5 节目录创建 `frontend/src` 下的 `api / views / components / stores / router / utils` 目录与占位文件。
4. **写依赖清单**：后端按 V1 技术栈表生成 `backend/pom.xml`（版本见第 4 节 §4.2）；前端生成 `frontend/package.json`。
5. **写环境配置**：生成 `.env.example`、`application-dev.yml` / `application-test.yml` / `application-prod.yml`（**所有敏感值用 `${VAR}` 占位，禁止明文**）。
6. **写工程规范文件**：`.editorconfig`、`backend/checkstyle.xml`、`frontend/.eslintrc.cjs`、`.gitignore`（必须忽略 `target/` `node_modules/` `dist/` `.env`）。
7. **写 docker-compose**：编排 `mysql:8.0` / `redis:7` / `rabbitmq:3-management` 三个基础设施容器。
8. **校验**：运行 `python scripts/check-structure.py <root>`，输出缺失目录 / 违规文件的清单；有错则逐项修复后重跑，直到通过。
9. **回填文档**：把最终目录树输出，供 `docs/开发架构视图.md` 的 V2「源码目录与包结构」章节直接引用（与 `jianai-arch-doc-sync` 联动）。

## 4. 本项目强制约束（违反即为错误）

### 4.1 后端四层包结构（=`开发架构视图 V2`，Skill 生成的一切必须与之逐字一致）

```
backend/src/main/java/com/jianai/
├── common/                         # 公共能力：Result、BizException、全局异常、工具
│   ├── result/Result.java
│   ├── exception/BizException.java
│   └── exception/GlobalExceptionHandler.java
├── <module>/                       # 每个一级功能模块一个顶层包
│   ├── controller/                 # 接入层：参数校验 + 路由，禁止业务逻辑
│   ├── application/                # 应用层：用例编排，@Transactional 只在此层
│   ├── domain/                     # 领域层：实体/值对象/领域服务/仓储接口，禁止框架依赖
│   └── infrastructure/             # 基础设施层：仓储实现、Mapper、外部适配
└── Jian.AiApplication.java
```

**本项目 7 个一级模块**（`<module>` 取值）：

| 模块包名 | 中文名 | 说明 |
|---|---|---|
| `store` | 门店管理 | 门店、营业时间、发型师归属 |
| `barber` | 技师管理 | 技师档案、技能标签、排班 |
| `appointment` | 预约管理 | 预约下单、改期、取消、状态机 |
| `member` | 会员与储值 | 会员等级、储值卡、积分、消费记录 |
| `service` | 服务项目 | 洗剪吹/烫染等项目、价目表 |
| `queue` | 排队叫号 | 到店签到、候客队列、叫号通知 |
| `report` | 经营报表 | 营业统计、技师业绩、会员增长（含缓存/预计算） |

前端 `frontend/src/views/` 与 `frontend/src/api/` 下需有对应 7 个同名目录。

### 4.2 技术栈版本（=`开发架构视图 V1`）

| 层 | 选型 | 版本 | 被否决的备选 |
|---|---|---|---|
| 后端框架 | Spring Boot | 3.2.x | NestJS（团队 Java 更熟，生态更全） |
| ORM | MyBatis-Plus | 3.5.x | JPA（复杂统计 SQL 用 MP 更灵活） |
| 数据库 | MySQL | 8.0 | PostgreSQL（团队运维经验在 MySQL） |
| 缓存 | Redis | 7.x | Caffeine（需分布式共享，选 Redis） |
| 消息 | RabbitMQ | 3.12 | Kafka（本量级 RabbitMQ 更轻，够用） |
| 前端框架 | Vue | 3.4 + Vite | React（团队 Vue 熟练） |
| UI 库 | Element Plus | 2.6 | Ant Design Vue |
| 构建 | Maven / pnpm | — | Gradle（统一 Maven 降低协作成本） |

### 4.3 硬性规则

- **依赖方向单向**：`controller → application → domain ← infrastructure`，任何反向/跨层引用都是错误
- **domain 层零框架**：不得出现 `org.springframework.*`、`com.baomidou.*`、`javax.servlet.*`
- **basePackage 固定** `com.jianai`，禁止改动
- **禁止明文密钥**：配置文件一律 `${ENV_VAR}` 占位；`.env` 必须进 `.gitignore`
- **构建产物不入库**：`target/`、`node_modules/`、`dist/`、`.env` 必须被忽略
- **环境隔离**：dev / test / prod 三套 profile，数据库名分别为 `jianai_dev / jianai_test / jianai_prod`

## 5. 输出物清单

初始化分支产出：
- `backend/pom.xml`、`backend/src/main/java/com/jianai/**`（各模块四层目录 + 占位类）
- `backend/src/main/resources/application-{dev,test,prod}.yml`、`application.yml`
- `frontend/package.json`、`frontend/vite.config.ts`、`frontend/src/{api,views,components,stores,router,utils}/`
- 根目录 `.gitignore`、`.editorconfig`、`.env.example`、`docker-compose.yml`
- `backend/checkstyle.xml`、`frontend/.eslintrc.cjs`
- 校验分支产出：结构校验报告（stdout）+ 缺失项修复建议清单

## 6. 自检清单

- [ ] `python scripts/check-structure.py .` 通过（0 error）
- [ ] 7 个一级模块 × 4 层包目录齐全，前端 7 个 views 目录齐全
- [ ] `pom.xml` / `package.json` 版本与 §4.2 技术栈表一致
- [ ] 三个 profile 配置文件存在，且无任何明文密码 / 密钥
- [ ] `.gitignore` 已包含 `target/ node_modules/ dist/ .env`
- [ ] `docker-compose.yml` 可 `docker compose config` 校验通过
- [ ] 无框架依赖出现在 `domain/` 目录（check-structure.py 已校验）

## 7. 常见错误与反例

**错误 1：把模块建在错误层级（平铺而非四层）**
```
错误：com/jianai/appointment/AppointmentController.java   ← 少了 controller 层
正确：com/jianai/appointment/controller/AppointmentController.java
```
四层必须显式成包，逻辑视图的分层才能在代码里一眼对应。

**错误 2：配置文件写入明文密码**
```yaml
# 错误
spring:
  datasource:
    password: root123
# 正确
spring:
  datasource:
    password: ${MYSQL_PASSWORD}
```
明文密钥入库是安全红线，也是任务书扣分项。

**错误 3：`.gitignore` 漏掉构建产物**
`target/`、`node_modules/` 被打进提交包，任务书明确扣 2 分。初始化时必须写入。

**错误 4：给每个模块重复造公共类**
`Result` / `BizException` 只在 `common/` 定义一次，禁止各模块各写一份。

**错误 5：环境配置数量不足**
只写 `application.yml` 而无 `-dev/-test/-prod` 三profile，无法满足 V5「配置与环境管理」要求。
