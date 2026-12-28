# ==========================================================
# 剪爱后端镜像 —— 多阶段构建
# 阶段1：Maven 构建（含分层依赖检查）
# 阶段2：JRE 运行时（非 root，最小攻击面）
# ==========================================================

# ---------- Stage 1: Build ----------
FROM maven:3.9-eclipse-temurin-17 AS builder

WORKDIR /build

# 先只复制 pom，利用 Docker 层缓存加速依赖下载
COPY pom.xml ./
COPY */pom.xml ./
RUN mvn -B -q dependency:go-offline

COPY . .
# -DskipTests：测试由 CI 阶段执行（见 05-开发架构视图 §5.6.2）
RUN mvn -B clean package -DskipTests

# ---------- Stage 2: Runtime ----------
FROM eclipse-temurin:17-jre-alpine

RUN apk add --no-cache curl tzdata \
    && cp /usr/share/zoneinfo/Asia/Shanghai /etc/localtime \
    && echo "Asia/Shanghai" > /etc/timezone \
    && addgroup -S app && adduser -S app -G app

WORKDIR /app

# 多模块构建：可执行 jar 由启动模块 jianai-app 产出，不在聚合 pom 的 target 下
COPY --from=builder /build/jianai-app/target/*.jar app.jar

# 非 root 运行（物理视图 §7.10）
USER app

EXPOSE 8080

ENV JAVA_OPTS="-Xms512m -Xmx1g -XX:+UseG1GC"

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
