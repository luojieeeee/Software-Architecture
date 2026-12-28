#!/usr/bin/env bash
# ==========================================================
# 剪爱（Jian.Ai）后端构建脚本
#
# 背景：本机未安装独立的 Maven，但 IntelliJ IDEA Ultimate 自带
#       Maven 3.9.5；且 Git Bash 无法直接执行 .cmd/.bat，
#       因此这里用 Java 直接启动 Maven 的 classworlds launcher，
#       等价于执行 mvn.cmd（mvn.cmd 内部也是同一行命令）。
#
# 用法（在本文件所在目录，即 backend/ 下执行）：
#   ./build.sh -v                 # 查看 Maven / JDK 版本
#   ./build.sh -N validate        # 只校验父 POM，不进子模块
#   ./build.sh clean install      # 全量构建
#   ./build.sh -pl jianai-common -am install
#                                 # 只构建指定模块及其依赖
#
# 所有参数原样透传给 Maven。
# ==========================================================
set -euo pipefail

# ---- 1. 定位 JDK（优先 JAVA_HOME，回退到已知安装路径）----
if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java.exe" ]; then
  JAVA_EXE="$JAVA_HOME/bin/java.exe"
elif [ -x "/e/JDK17/bin/java.exe" ]; then
  JAVA_EXE="/e/JDK17/bin/java.exe"
elif command -v java >/dev/null 2>&1; then
  JAVA_EXE="$(command -v java)"
else
  echo "[ERROR] 未找到 java.exe。请设置 JAVA_HOME 指向 JDK 17。" >&2
  exit 1
fi

# ---- 2. 定位 Maven（IDEA 自带）----
MVN_HOME_CANDIDATES=(
  "/d/Programs/IntelliJ IDEA Ultimate/plugins/maven/lib/maven3"
  "/c/Program Files/JetBrains/IntelliJ IDEA Ultimate/plugins/maven/lib/maven3"
  "${M2_HOME:-}"
  "${MAVEN_HOME:-}"
)
MVN_HOME=""
for c in "${MVN_HOME_CANDIDATES[@]}"; do
  [ -z "$c" ] && continue
  if [ -f "$c/boot/plexus-classworlds-2.7.0.jar" ]; then MVN_HOME="$c"; break; fi
  if [ -f "$c/boot/plexus-classworlds-2.6.0.jar" ]; then MVN_HOME="$c"; break; fi
done
if [ -z "$MVN_HOME" ]; then
  echo "[ERROR] 未找到 Maven。请在脚本 MVN_HOME_CANDIDATES 中补充路径。" >&2
  exit 1
fi

# classworlds jar（兼容不同版本）
CW_JAR="$(ls "$MVN_HOME"/boot/plexus-classworlds-*.jar 2>/dev/null | head -1)"
if [ -z "$CW_JAR" ]; then
  echo "[ERROR] $MVN_HOME/boot 下未找到 plexus-classworlds jar。" >&2
  exit 1
fi

# ---- 3. 项目根目录（Windows 风格，Maven 需要）----
PROJ_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJ_DIR_WIN="$(cd "$PROJ_DIR" && pwd -W 2>/dev/null || echo "$PROJ_DIR")"

echo "[INFO] java      : $JAVA_EXE"
echo "[INFO] maven home: $MVN_HOME"
echo "[INFO] project   : $PROJ_DIR_WIN"
echo "[INFO] args      : $*"
echo "----------------------------------------"

exec "$JAVA_EXE" \
  -classpath "$CW_JAR" \
  "-Dclassworlds.conf=$MVN_HOME/bin/m2.conf" \
  "-Dmaven.home=$MVN_HOME" \
  "-Dlibrary.jansi.path=$MVN_HOME/lib/jansi-native" \
  "-Dmaven.multiModuleProjectDirectory=$PROJ_DIR_WIN" \
  org.codehaus.plexus.classworlds.launcher.Launcher \
  "$@"
