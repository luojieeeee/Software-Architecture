# 02-开发Skill · 剪爱（Jian.Ai）理发门店预约平台

> 《软件体系架构》课程大作业第五章交付物 · 开发用 AI Skill 包
> 项目：**剪爱** —— 连锁理发门店的预约 / 会员 / 技师管理平台
> 技术栈：Spring Boot 3 + Vue 3 + MySQL 8 + Redis 7 + RabbitMQ 3.12

## 为什么需要这套 Skill

通用 AI 不了解"剪爱"的项目约定，容易生成"能跑但破坏架构"的代码——比如把业务逻辑写进 Controller、
让 domain 层依赖 Spring、把事务标注在 Repository 上。本 Skill 包把这些**架构约束写死成 AI 可执行的规则**，
让 AI 生成代码/文档时自动遵守。

## Skill 清单

| Skill | 目录 | 解决什么问题 | 可执行资产 |
|---|---|---|---|
| **项目脚手架 / 规范初始化** | `project-scaffold/` | 新环境一键还原工程结构与规范 | `scripts/init-module.sh`（模块脚手架生成）<br>`scripts/check-structure.py`（结构校验） |
| **业务模块代码生成** | `module-generator/` | 新增模块代码风格统一、不破坏分层 | `templates/*.java.tpl`（5 个分层代码模板）<br>`scripts/check-layering.py`（分层依赖校验） |
| **架构文档反向同步** | `arch-doc-sync/` | 代码改了文档没改 → 文档与实现脱节 | `scripts/scan-structure.py`（目录树）<br>`scripts/scan-api.py`（接口清单）<br>`scripts/scan-deps.py`（依赖图）<br>`scripts/scan-ddl.py`（数据字典）<br>`scripts/check-doc-code.py`（一致性核对） |

## 快速开始

```bash
# 1. 初始化一个业务模块（以"预约"为例）
bash project-scaffold/scripts/init-module.sh appointment ./backend

# 2. 生成模块代码后，校验是否破坏分层
python module-generator/scripts/check-layering.py backend/src/main/java

# 3. 校验整体工程结构
python project-scaffold/scripts/check-structure.py .

# 4. 把代码结构同步回设计文档
python arch-doc-sync/scripts/scan-structure.py backend/src/main/java > 01-架构设计文档/snippets/V2-目录结构.md
python arch-doc-sync/scripts/scan-api.py      backend/src/main/java > 01-架构设计文档/snippets/L6-接口清单.md
```

> Windows 下 `python` 建议用托管解释器绝对路径，或直接使用系统 Python 3。

## 架构约定（三个 Skill 共享的约束基准）

依赖方向**单向**：`controller → application → domain ← infrastructure`

- **controller**：参数校验 + 路由，禁业务逻辑、禁直连 Repository、禁 `@Transactional`
- **application**：用例编排，`@Transactional` 只在此层
- **domain**：实体/值对象/领域服务/仓储接口，**零框架依赖**
- **infrastructure**：仓储实现、Mapper、外部适配

7 个一级模块：`store`（门店）/ `barber`（技师）/ `appointment`（预约）/
`member`（会员储值）/ `service`（服务项目）/ `queue`（排队叫号）/ `report`（经营报表）

覆盖任务书 4 类复杂度场景：C1 多角色权限（顾客/技师/店长/管理员）、
C2 预约状态机（6 状态）、C3 异步通知（RabbitMQ）、C4 经营报表（Redis 缓存/预计算）。

## 目录结构

```
02-开发Skill/
├── README.md                       # 本文件
├── usage-log.md                    # 使用记录（≥5 次，含反思）
├── reflection.md                   # Skill 迭代反思（加分）
├── project-scaffold/
│   ├── SKILL.md
│   └── scripts/{init-module.sh, check-structure.py}
├── module-generator/
│   ├── SKILL.md
│   ├── templates/{Controller, ApplicationService, Entity, Repository, RepositoryImpl}.java.tpl
│   └── scripts/check-layering.py
└── arch-doc-sync/
    ├── SKILL.md
    └── scripts/{scan-structure.py, scan-api.py, scan-deps.py, scan-ddl.py, check-doc-code.py}
```

## 与评分对照

| 评分项（2 分/项） | 对应交付 |
|---|---|
| 数量与规范完整性 | 3 个 Skill；frontmatter 完整；正文七要素齐全 |
| 与架构约束的一致性 | Skill 内规范 = 开发架构视图 V2（包结构）/ V7（编码规范） |
| 可执行资产质量 | 7 个脚本（均已验证可运行）+ 5 个代码模板 |
| 实效与反思 | `usage-log.md`（≥5 次记录）+ `reflection.md`（迭代闭环） |
