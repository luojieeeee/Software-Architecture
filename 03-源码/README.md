# 03-源码

## 一键启动

- Windows 双击 `start-dev.cmd`，或在 PowerShell 中执行 `.\start-dev.ps1`
- 脚本会自动检查 `Docker`、`JDK 17`、`Node.js 18+`
- 脚本会先启动 `mysql + redis + rabbitmq`，再分别拉起后端和前端开发服务
- 若默认端口被占用，会自动选择空闲端口并在终端中打印最终访问地址

> 状态：**已包含可运行源码与本地启动脚本**

## 顾客端 APK 答辩

1. 在答辩电脑上启动 Docker Desktop，双击项目根目录的 `一键启动.bat`。仅演示 APK 时，也可从源码目录运行 `powershell -ExecutionPolicy Bypass -File .\deploy\start-all.ps1 -SkipFrontend`。
2. 手机和电脑接入同一 Wi-Fi。在 Android 手机上安装 `04-演示/JianAi-Customer.apk`，在登录页填写 `http://<电脑的局域网 IPv4>:8080`。可在电脑上运行 `ipconfig` 查看当前 Wi-Fi 地址。
3. 点击顾客演示账号填充凭据并登录。演示可依次打开门店与技师、创建预约、在「我的预约」中模拟支付，查看当前和历史预约，再查看会员页面。
4. 排队演示时，顾客在「排队」页现场取号，或在已确认预约上办理到店签到。用技师、店长或管理员账号打开后台「排队叫号」，依次点击「叫号」和「开始服务」。顾客端打开任一业务页面都可收到应用内提醒。后台按现场服务输入分钟数，预约服务最迟在预约结束时释放技师。

APK 使用本地 WebView 加载顾客端资源，业务请求发往电脑后端。支付使用课堂演示的模拟网关。手机安装包需要 Android 7.0 或更新版本，使用调试证书签名。

在 PowerShell 中将 `JAVA_HOME` 指向 JDK 17，并使用 Node.js、Android SDK Platform 35 和 Build Tools 34.0.0 重建 APK。

```powershell
.\android\build-apk.ps1 -SdkPath 'C:\path\to\Android\Sdk' -VersionCode 10 -VersionName '1.0-demo.10'
```

## 预约并发验收

启动后端和本地 MySQL 后，在 `backend` 目录执行 `python .\verify_concurrency.py`。脚本通过演示验证码注册 10 个临时顾客账号，让它们同时预约同一门店、技师和时段，要求恰好 1 个预约成功，其余请求返回时段冲突。脚本结束时会删除临时顾客、验证码、预约和对应支付单。

## 计划结构

```
03-源码/
├── docker-compose.yml          # MySQL 8 + Redis 7 + RabbitMQ 3 一键编排
├── backend/                    # Spring Boot 3.2 多模块（Maven）
│   ├── jianai-common/          # Result<T>、异常、工具类
│   ├── jianai-store/           # 门店
│   ├── jianai-barber/          # 技师 + 排班
│   ├── jianai-appointment/     # 预约（纵切 MVP 核心）
│   ├── jianai-member/          # 会员 + 储值
│   ├── jianai-service/         # 服务项目
│   ├── jianai-queue/           # 排队叫号
│   └── jianai-report/          # 经营报表
├── frontend/                   # Vue 3 单工程分区
│   └── src/
│       ├── views/customer/     # 顾客端 H5
│       ├── views/admin/        # 管理端 PC 后台
│       └── shared/             # Design Token、请求封装、状态机枚举
└── docs/
    └── ddl/                    # Flyway 迁移脚本 V1__*.sql
```

## 开发顺序（纵切 MVP）

1. Docker Compose 起基础设施
2. `jianai-project-scaffold` 生成多模块骨架
3. 打通 `store → barber → appointment` 预约主链路（含状态机、Redis 锁、RabbitMQ 通知）
4. 用 `jianai-module-generator` 横向复制其余模块
5. 用 `jianai-arch-doc-sync` 回填架构文档并核对一致性

## 统一规范

- 接口返回统一 `Result<T>`：`{code, message, data}`
- 分层：`controller → application → domain ← infrastructure`（ADR-003，R1–R6 由 `check-layering.py` 校验）
- 包名前缀：`com.jianai.<module>`
- 表名前缀：`t_<模块缩写>_*`
