# 剪爱 · Docker Compose 部署说明

> 文档：01-架构设计文档/07-物理架构视图.md

## 目录

| 文件 | 说明 |
|---|---|
| `docker-compose.yml` | 五容器编排：MySQL / Redis / RabbitMQ / Backend / Nginx |
| `Dockerfile` | 后端多阶段构建，JRE 17 + 非 root 运行 |
| `nginx.conf` | 前端托管 + `/api` 反向代理 + SPA 路由回退 |
| `.env.example` | 环境变量模板（复制为 `.env` 后使用） |
| `backup.sh` | MySQL 每日备份，保留 7 天 |
| `initdb/` | 容器首次启动执行的初始化 SQL（可选） |
| `start-all.ps1` | **一键启动**：Docker 就绪 → 中间件 healthy → 后端 :8080 → 前端 :5173 |
| `stop-all.ps1` | **一键停止**：按端口回收前后端进程（默认保留中间件容器） |

## 一键启动（开发环境 · 推荐）

日常开发不必走完整镜像部署，双击项目根目录的 **`一键启动.bat`** 即可：

1. Docker Desktop 未运行时自动拉起并等待就绪；
2. 拉起 `mysql / redis / rabbitmq` 并等 healthy（**不会**启 compose 里的 `backend` / `web`，那两个是镜像部署用的，会与本地 jar + Vite 抢 8080 / 80）；
3. 本地 jar 启动后端 `:8080`，用**真实登录接口**自检（能返回 200 即认为 DB / Redis / JWT 全通）；
4. Vite 启动前端 `:5173`，HTTP 200 即就绪；
5. 自动打开浏览器，并打印演示账号。

停止用 **`一键停止.bat`**（默认保留中间件容器，命令行加 `-StopMiddleware` 一起停）。

```powershell
# 等价命令行用法
powershell -ExecutionPolicy Bypass -File 03-源码\deploy\start-all.ps1 -NoBrowser
powershell -ExecutionPolicy Bypass -File 03-源码\deploy\stop-all.ps1  -StopMiddleware
```

- **幂等**：端口已在监听就复用；容器已 running 则不 recreate（避免重建打断现有环境）。
- **脱离启动窗口**：服务进程经 `Win32_Process.Create` 拉起，父进程是 `WmiPrvSE`，关掉启动窗口服务仍在跑。
- 日志落盘：`deploy/logs/backend.out.log`、`frontend.out.log`（`*.err.log` 为错误流）。

> 完整镜像部署（含 Backend / Nginx 容器）见下文「第 4 步」。

## 前置条件

- Docker Engine ≥ 20.10（Windows 建议 WSL2 后端）
- Docker Compose V2（`docker compose` 命令，注意无连字符）
- 可用磁盘 ≥ 10 GB（镜像约 1.5 GB）

## 磁盘占用账本（本机实测 2026-10-17）

很多人以为「Docker 很吃 C 盘」，其实要分清**四笔账**：

| # | 项目 | 位置 | 大小 | 能否搬走 |
|---|---|---|---|---|
| 1 | Docker Desktop **程序本体** | `C:\Program Files\Docker` | **3.3 GB** | ❌ 安装位置不可选 |
| 2 | WSL 虚拟磁盘（**镜像 / 容器 / 命名卷全在这里**） | `E:\DockerWsl`（由 `01-fix-wsl.ps1` 改） | 动态增长，上限 64 GB | ✅ 已搬到 E 盘 |
| 3 | Docker 配置 + 日志 | `%APPDATA%\Docker`、`%LOCALAPPDATA%\Docker` | 约 1 MB（日志实挂在 F 盘） | 无所谓 |
| 4 | **deploy 配置文件**（本目录） | `E:\jianai-deploy` | **56 KB** | ✅ 默认已在 E 盘 |

**结论**：真正的大头是 ① 和 ②。① 躲不掉但已经存在、不新增；② 已经挪到 E 盘。
日常使用中 C 盘**不会再增长**。

### C 盘告警（已解决）

> 2026-10-17 用户扩容并清理后：`C:` 总量 234 GB / 已用 191 GB / **可用 43 GB（82%）**，
> 已满足 Docker 运行需求。

### 内存配置建议（2026-10-17 已改为 WSL 全局 4 GB）

你当前配置的是 **WSL 全局内存**（适用于 Linux 的 Windows 子系统设置 → 内存大小 = 4096 MB），
这是 Windows 11 较新版本的推荐方式，**优先级高于 Docker Desktop 旧版 `MemoryMiB`**。

这个值**正好够用**：

| 服务 | limit | 实测占用（空载） |
|---|---|---|
| MySQL | 2 GiB | 约 425 MiB |
| RabbitMQ | 1 GiB | 约 131 MiB |
| Redis | 512 MiB | 约 5 MiB |
| Spring Boot 后端（预估） | 1.5 GiB | 约 700–900 MiB |
| **合计** | 5.5 GiB | **约 1.3 GiB 实际** |

`limit` 只是天花板，不会预分配。4 GB 全局内存留了约 3 倍余量。

**注意**：截图里的「交换大小 1024 MB」是 WSL 的 swap 文件，当物理内存不足时会把不活跃内存
换到磁盘。1 GB 够用，但若后端启动后频繁 GC 或被 OOM kill，可调大至 2048 MB。

### 让 4 GB 生效的正确操作

只改 GUI 不重启，WSL VM 还是按旧内存跑：

```powershell
# 1. 完全退出 Docker Desktop（托盘图标 → Quit Docker Desktop）
# 2. 彻底关闭 WSL VM
wsl --shutdown
# 3. 重新打开 Docker Desktop，等待 Engine running
```

然后验证：

```bash
docker info | grep "Total Memory"
# 应显示约 3.6–3.8 GiB（接近 4 GB，不会精确等于 4096 MB）
```

如果重启后仍显示 7.x GiB，说明配置未落盘，请检查：

- `%USERPROFILE%\.wslconfig` 是否存在并包含 `memory=4096MB`
- 是否用了较旧版 Windows / WSL，需要用 `Settings → Resources → Memory` 路径

### 更旧的 Docker Desktop 路径（备用）

若你的 Docker Desktop 版本仍读取 `%APPDATA%\Docker\settings-store.json`：

| 路径 | 字段 | 推荐值 |
|---|---|---|
| Docker Desktop Settings → Resources → Advanced | Memory | **4096 MB** |
| Docker Desktop Settings → General | Resource Saver | **OFF** |

---

## Windows 首次上手（本机为 Windows + WSL2 后端）

### 第 0 步 · 启动 Docker Desktop

1. 开始菜单搜索 **Docker Desktop** 并打开（或双击
   `C:\Program Files\Docker\Docker\Docker Desktop.exe`）。
2. 等待左下角状态由橙色 `Starting...` 变为**绿色 `Engine running`**（首次约 1–3 分钟）。
3. 确认左下角显示 **Linux containers**（不是 Windows containers）。

### 第 1 步 · 必须调整的两项配置（否则会失败）

在 Docker Desktop → 右上角齿轮 **Settings** 中：

| 位置 | 项目 | 默认值 | **改成** | 不改的后果 |
|---|---|---|---|---|
| **Resources → Advanced** | Memory | **2 GB** | **4–6 GB** | MySQL 实际约 600MB–1GB + RabbitMQ 约 350MB + WSL 自身开销，2 GB 太紧，极易触发 OOM 被杀 |
| **Resources → Advanced** | Disk image size | 64 GB | 保持 | 够用 |
| **General** | **Resource Saver** | **开启** | **关闭** | 容器 5 分钟无访问会被自动**暂停**，答辩演示时会突然卡住 |
| **Resources → File sharing** | 共享盘 | 仅 C 盘 | 若要在 E 盘运行则加 `E:\` | 项目在 E 盘，不加会挂载失败 |

改完点 **Apply & Restart**，等重新变绿。

### 第 2 步 · 避开中文路径（强烈建议）

本项目路径含中文（`...\S26051198骆杰剪爱app\03-源码\deploy`），
Docker 的 bind mount 在这类路径上常出问题。**建议复制到英文路径运行**：

```powershell
# 在本文件所在目录执行（PowerShell）
powershell -ExecutionPolicy Bypass -File .\00-first-run.ps1
```

该脚本默认把部署文件复制到 **`E:\jianai-deploy\`** 并生成 `.env`（纯英文、无空格路径）。
也可指定其它卷：

```powershell
powershell -ExecutionPolicy Bypass -File .\00-first-run.ps1 -TargetDir "F:\jianai-deploy"
```

> **关于磁盘占用**：整个 deploy 目录只有 **约 56 KB**（6 个文本文件），复制到哪都无所谓。
> Docker 的镜像、容器、命名卷**不在这里**——它们在 WSL 虚拟磁盘里，位置由 `01-fix-wsl.ps1`
> 改为 `E:\DockerWsl`。本机 C 盘仅剩约 7 GB，所以默认选 E 盘。
>
> C 盘上真正躲不掉的是 **Docker Desktop 程序本体约 3.3 GB**（`C:\Program Files\Docker`），
> 安装位置不可选，与本节操作无关。

#### 本机适配说明（重要）

`E:\jianai-deploy\` 是**运行副本**，`03-源码\deploy\` 是**交付物**，二者刻意区分：

| | 路径 | 端口 | 用途 |
|---|---|---|---|
| 交付物 | `03-源码\deploy\docker-compose.yml` | `3306:3306` | 与 `07-物理架构视图.md` §7.4 拓扑图一致 |
| 运行副本 | `E:\jianai-deploy\docker-compose.yml` | **`3307:3306`** | 本机 3306 已被占用，故改主机侧端口 |

> 原因：本机装有 **Windows 版 MySQL 服务**（`mysqld.exe`）占用了 3306。
> **只有主机侧端口改变**，容器内 MySQL 仍监听 3306，
> 因此 backend 的 `SPRING_DATASOURCE_URL=jdbc:mysql://mysql:3306/jianai` **不需要改**——
> 那是 Docker 内部网络地址，与主机端口映射无关。
>
> 你本机连数据库请用 `localhost:3307`（账号 `root` / `Jianai@2026`，或 `jianai` / `Jianai@2026`）。
>
> 若换一台 3306 空闲的机器，直接沿用交付物原文件即可，`docker-compose.yml` 无需改动。
>
> ⚠️ **注意**：`docker-compose.override.yml` 对 `ports` 是**追加**而非替换——
> 用它覆盖端口会在保留 3306 的同时新增 3307，**冲突依旧存在**。要改端口请直接改主文件的 `ports`。

### 第 3 步 · 先只起中间件（后端还没写，先验证环境）

```powershell
cd E:\jianai-deploy          # 或 cd ~\jianai-deploy（旧路径）

docker compose pull                       # 预拉取镜像，约 1.5 GB，视网速 5-20 分钟
docker compose up -d mysql redis rabbitmq
docker compose ps                         # 三个都应显示 Up (healthy)
```

### 第 4 步 · 验证（对应文档 §7.8 的 V1 / V5 / V6）

```bash
# V5 数据卷连通 + 字符集
docker compose exec mysql mysql -uroot -p -e "SHOW VARIABLES LIKE 'character_set_server';"
# 期望 utf8mb4

# 建库确认
docker compose exec mysql mysql -uroot -p -e "SHOW DATABASES LIKE 'jianai';"

# Redis
docker compose exec redis redis-cli ping          # 期望 PONG

# RabbitMQ 管理台：浏览器打开 http://localhost:15672
# 账号密码见 .env（默认 jianai / Jianai@2026）
```

---

## 完整启动（后端与前端完成后）

```bash
cd 03-源码/deploy          # 或英文路径副本

cp .env.example .env       # 首次：生成环境变量文件

docker compose pull        # 建议先预拉取镜像（约 1.5GB）
docker compose up -d       # 后台启动全部服务
docker compose ps          # 等待全部 healthy
```

## 验证（对应文档 §7.8 V1–V9）

```bash
# V1 容器状态：5 个全部 Up (healthy)
docker compose ps

# V2 后端健康
curl http://localhost:8080/actuator/health      # 期望 {"status":"UP"}

# V3 前端：浏览器打开 http://localhost

# V5 数据表数量：期望 18 张
docker compose exec mysql mysql -ujianai -pjianaipwd jianai -e "SHOW TABLES"

# V6 RabbitMQ 管理台：http://localhost:15672
#    期望存在 jianai.topic 交换机 + 4 个业务队列 + 死信队列
```

## 常用运维

```bash
docker compose logs -f backend      # 跟踪后端日志
docker compose restart backend      # 重启后端
docker compose down                 # 停止（保留数据卷）
docker compose down -v              # 停止并**删除数据**（慎用）
bash backup.sh                      # 手动备份
```

## 端口说明

| 端口 | 服务 | 演示环境建议 |
|---|---|---|
| 80 | Nginx（前端 + API 代理） | ✅ 保留 |
| 8080 | 后端直连 | 注释掉 |
| 3306 | MySQL | 注释掉 |
| 6379 | Redis | 注释掉 |
| 5672 / 15672 | RabbitMQ / 管理台 | 注释掉 |

> 注释 `docker-compose.yml` 中对应 `ports:` 段即可关闭宿主映射，
> 容器间仍通过 `jianai-net` 内网互通，符合最小暴露原则（§7.10）。

## 故障排查

| 现象 | 排查 |
|---|---|
| backend 一直 `starting` | `docker compose logs backend`，常见为 Flyway 迁移失败或 MySQL 未就绪 |
| MySQL `unhealthy` | 首次启动需 30s+ 初始化，属正常；超时检查磁盘空间 |
| 前端 404 | 确认 `../frontend/dist` 已构建（`pnpm build`） |
| 接口 502 | Nginx 无法解析 `backend`，检查是否同属 `jianai-net` |
| 时间差 8 小时 | 检查 `TZ=Asia/Shanghai` 与 JDBC `serverTimezone=Asia/Shanghai` |
| **`ports are not available: ... bind: Only one usage of each socket address`** | **主机端口已被占用**。查 `netstat -ano \| findstr :3306`，再用 `tasklist /FI "PID eq <pid>"` 定位程序。本机即 Windows MySQL 服务占了 3306。**改主机侧端口即可，容器内端口不要动**（见上文「本机适配说明」） |
| 加了 `docker-compose.override.yml` 改端口却仍报占用 | Compose 对 `ports` 是**追加**不是替换，旧端口仍在。直接改主 `docker-compose.yml` |
| 容器 `Exited (137)` | 被 OOM 杀掉，调大 Docker Desktop → Settings → Resources → Memory |

---

## 专题故障：A timeout occurred while setting up Docker in WSL

### 症状

Docker Desktop 启动后弹窗：

```
A timeout occurred while setting up Docker in WSL.
Restart Docker Desktop. If the issue persists, collect diagnostics and submit an issue.
```

### 根因（本机实测确认）

查 `%LOCALAPPDATA%\Docker\log\host\monitor.log.*` 可见真实错误：

```
[main.wslexec][E] wsl.exe -d docker-desktop-data -e /wsl-keepalive failed: exit status 0xffffffff
(stdout: "无法将磁盘“\\?\<HOME>\AppData\Local\Docker\wsl\data\ext4.vhdx”附加到 WSL2: 拒绝访问。
错误代码： Wsl/Service/CreateInstance/MountDisk/HCS/E_ACCESSDENIED")
```

**关键**：`<HOME>\AppData\Local\Docker` 是一个**跨卷符号链接**（本机指向 `F:\appdata\Docker`）。
WSL2/HCS **拒绝挂载通过跨卷符号链接访问到的 VHDX**，于是 `docker-desktop-data` 发行版起不来，
后续所有初始化步骤全部超时。

### 修复

**第 1 步（1 分钟，先试）**——完全退出 Docker Desktop（托盘 → Quit），然后重启电脑。
若报的是临时性 HCS 状态残留，重启即可恢复。

**第 2 步（治本）**——让 Docker 直接使用**非符号链接的真实路径**：

```powershell
# 先完全退出 Docker Desktop（托盘图标 -> Quit Docker Desktop）
powershell -ExecutionPolicy Bypass -File .\01-fix-wsl.ps1
```

### 放哪个盘？

**可以放任意盘**——Docker Desktop 的 WSL 数据目录就是可配置的（`CustomWslDistroDir`）。
唯一的硬性约束是：**目标路径必须是同一卷上的真实目录，不能经过跨卷符号链接**。
放哪个盘无所谓，怎么放才关键。

本机实测各卷剩余空间：

| 卷 | 可用 | 评价 |
|---|---|---|
| **G:** | 446 GB | 最充裕 |
| **E:** | 387 GB | 充裕，且项目就在 E 盘 |
| F: | 190 GB | 够用（旧数据也在这） |
| D: | 66 GB | 够用 |
| **C:** | **7.3 GB** | ❌ 放不下（镜像约 1.5 GB + vhdx 会动态增长到 64 GB） |

默认行为：脚本会自动挑空间最大的卷，建 `X:\DockerWsl`。也可以手动指定：

```powershell
powershell -ExecutionPolicy Bypass -File .\01-fix-wsl.ps1 -TargetDir "E:\DockerWsl"
```

> 路径建议用**纯英文、无空格**（如 `E:\DockerWsl`）。含中文或空格虽通常可用，
> 但 WSL 挂载路径解析时更容易出意外。本项目位于 `E:\Software Architecture\...`（含空格），
> 因此不建议把 WSL 数据目录放在项目路径下。

### 脚本做的事

| # | 动作 | 说明 |
|---|---|---|
| 0 | 列出各卷剩余空间并让你选目标 | 默认自动挑最大卷 |
| 1 | 在目标盘建立真实目录，并**校验不是符号链接** | 若误选符号链接会直接拒绝执行 |
| 2 | 把旧 `ext4.vhdx` 重命名为 `.vhdx.old` | 同卷操作，**瞬时完成，不删除任何数据** |
| 3 | 备份并改写 `settings-store.json` 的 `CustomWslDistroDir` | 原文件存为 `.bak` |
| 4 | 执行 `wsl --shutdown` | 清理残留状态 |

然后重启电脑 → 启动 Docker Desktop。确认可用后再删除 `.old` 文件回收约 10 GB。

### 为什么不直接搬移旧的 10 GB vhdx？

那个 `ext4.vhdx` 已经处于 WSL 拒绝挂载的状态，内容实际不可用。
跨卷复制 10 GB 要几分钟，复制完照样挂不上。所以默认做法是**原地重命名保留**（可逆、瞬时），
让 Docker 在新位置重建一个干净的。

如果你确实想保留旧数据（比如里面有已拉取的镜像），加 `-MigrateData`：

```powershell
powershell -ExecutionPolicy Bypass -File .\01-fix-wsl.ps1 -TargetDir "E:\DockerWsl" -MigrateData
```

### 三个叠加因素（本机同时存在）

| # | 因素 | 影响 |
|---|---|---|
| 1 | **跨卷符号链接** C→F | WSL 拒绝挂载 VHDX（**主因**） |
| 2 | **C 盘仅剩 7.3 GB** | 即使把数据目录搬回 C 盘也不够放镜像 |
| 3 | 旧 `ext4.vhdx` 达 **10.1 GB** 且状态脏 | 促成了挂载失败 |

> 所以正解是：**留在空间充足的盘上，但改成直连路径**——既避开符号链接，又不占用紧张的 C 盘。

### 备选：GUI 方式（Docker 能启动时可用）

`Settings → Resources → Advanced → Disk image location → Browse` 改成 `E:\DockerWsl`。
Docker Desktop 会自行迁移 vhdx。但当前 Docker 起不来，GUI 内的迁移同样会失败，
所以**先跑脚本**，等 Docker 正常后再用 GUI 二次确认路径。

### 附带建议

C 盘 97% 已满，后续拉取镜像（约 1.5 GB）与构建仍需空间。建议用
Windows 设置 → 系统 → 存储 → 临时文件 清理，或安装 TreeSize Free 定位大目录。
