#!/usr/bin/env bash
# ==========================================================
# 本地直接运行后端 jar（不构建镜像），对接 Docker 中的三中间件。
#
# 适用场景：开发时改完代码想快速验证，比重建镜像快得多。
# 镜像部署路径见 README「第 4 步」。
#
# 用法：
#   ./run-backend-local.sh                          # 用默认 jar 路径
#   ./run-backend-local.sh /path/to/other.jar       # 指定 jar
#   ./run-backend-local.sh jar --logging.level.org.springframework.security=DEBUG
#                                                     # 透传 Spring Boot 启动参数
#
# 前置条件：docker compose up -d mysql redis rabbitmq 已全部 healthy
# ==========================================================
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ENV_FILE="$SCRIPT_DIR/.env"
JAR="${1:-$SCRIPT_DIR/../backend/jianai-app/target/jianai-app-0.1.0-SNAPSHOT.jar}"

if [[ ! -f "$JAR" ]]; then
    echo "错误：找不到 jar：$JAR" >&2
    echo "先执行：cd ../backend && ./build.sh package" >&2
    exit 1
fi

# 从 .env 读取（KEY=VALUE 简单格式，无引号）；缺失时用与 compose 一致的默认值
read_env() { grep -E "^$1=" "$ENV_FILE" 2>/dev/null | head -1 | cut -d= -f2-; }

DB_PASS="$(read_env MYSQL_PASSWORD)";  DB_PASS="${DB_PASS:-Jianai@2026}"
DB_USER="$(read_env MYSQL_USER)";      DB_USER="${DB_USER:-jianai}"
MQ_USER_V="$(read_env MQ_USER)";       MQ_USER_V="${MQ_USER_V:-jianai}"
MQ_PASS_V="$(read_env MQ_PASS)";       MQ_PASS_V="${MQ_PASS_V:-Jianai@2026}"
JWT_SECRET_V="$(read_env JWT_SECRET)"

if [[ -z "$JWT_SECRET_V" || "$JWT_SECRET_V" == __________* ]]; then
    echo "错误：$ENV_FILE 中的 JWT_SECRET 未设置（HS256 要求至少 32 字节）" >&2
    exit 1
fi

# MySQL 主机侧端口：本机 3306 被 Windows 版 MySQL 占用，容器映射到 3307（见 README）
DB_PORT="${DB_PORT:-3307}"

# 解析可用的 JDK 17。
# 不能直接用 PATH 里的 java：本机 PATH 残留了 Oracle javapath 的桩程序
# （指向已卸载的 JDK，java -version 静默退出、无任何输出），
# 必须实际执行 -version 并检查输出才能判定可用。
resolve_java() {
    local candidates=()
    [[ -n "${JAVA_HOME:-}" && -x "$JAVA_HOME/bin/java" ]] && candidates+=("$JAVA_HOME/bin/java")
    candidates+=("/e/JDK17/bin/java")          # 本机 JDK 17 安装位置
    candidates+=("$(command -v java 2>/dev/null || true)")
    local c
    for c in "${candidates[@]}"; do
        [[ -n "$c" && -x "$c" ]] || continue
        if "$c" -version 2>&1 | grep -q "version"; then
            echo "$c"
            return 0
        fi
    done
    return 1
}

JAVA_BIN="$(resolve_java)" || {
    echo "错误：找不到可用的 JDK 17（已尝试 JAVA_HOME、/e/JDK17、PATH）" >&2
    exit 1
}
echo "  JDK     : $JAVA_BIN"

echo "启动后端：$JAR"
echo "  数据库 : localhost:${DB_PORT}  Redis: localhost:6379  MQ: localhost:5672"

# 日志落盘，便于排查（TaskOutput 在本环境不可用）
LOG_FILE="${LOG_FILE:-/tmp/backend-run.log}"
echo "  日志   : $LOG_FILE" >&2
: > "$LOG_FILE"

# env -u：剥离 SERVER__PORT / SERVER__HOST。
# Spring Boot 宽松绑定会把 SERVER__PORT 当成 server.port（双下划线 → 点），
# 某些工具链环境自带这两个变量，不剥离会导致端口被劫持成随机值。
exec env -u SERVER__PORT -u SERVER__HOST \
    JDBC_URL="jdbc:mysql://localhost:${DB_PORT}/jianai?useUnicode=true&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true" \
    DB_USER="$DB_USER" \
    DB_PASSWORD="$DB_PASS" \
    REDIS_HOST=localhost \
    MQ_HOST=localhost \
    MQ_USER="$MQ_USER_V" \
    MQ_PASSWORD="$MQ_PASS_V" \
    JIANAI_JWT_SECRET="$JWT_SECRET_V" \
    "$JAVA_BIN" -jar "$JAR" "$@" >> "$LOG_FILE" 2>&1
