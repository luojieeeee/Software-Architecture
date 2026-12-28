#!/usr/bin/env bash
# 剪爱(Jian.Ai) · 模块脚手架初始化脚本
# 用法: bash scripts/init-module.sh <module-name> [backend-root]
#   例: bash scripts/init-module.sh appointment ./backend
#
# 作用: 为指定一级模块创建四层包目录 + 占位类骨架,
#       包结构严格对齐《开发架构视图 V2》。
# 说明: 幂等——已存在的目录/文件不会覆盖。

set -euo pipefail

MODULE="${1:-}"
BACKEND_ROOT="${2:-./backend}"

if [[ -z "$MODULE" ]]; then
  echo "用法: bash scripts/init-module.sh <module-name> [backend-root]"
  echo "示例: bash scripts/init-module.sh appointment ./backend"
  exit 1
fi

# 本项目允许的一级模块白名单（与 SKILL.md §4.1 一致）
VALID_MODULES=("store" "barber" "appointment" "member" "service" "queue" "report")
ok=0
for m in "${VALID_MODULES[@]}"; do
  [[ "$m" == "$MODULE" ]] && ok=1
done
if [[ $ok -eq 0 ]]; then
  echo "❌ 未知模块: $MODULE"
  echo "   合法模块: ${VALID_MODULES[*]}"
  echo "   若确需新增一级模块, 请先更新 SKILL.md §4.1 与《开发架构视图 V2》"
  exit 1
fi

PKG_ROOT="$BACKEND_ROOT/src/main/java/com/jianai"
MODULE_DIR="$PKG_ROOT/$MODULE"

# 模块名 -> 大驼峰类名前缀（appointment -> Appointment）
PREFIX=$(echo "$MODULE" | sed -r 's/(^|_)([a-z])/\U\2/g')

LAYERS=("controller" "application" "domain" "infrastructure")

echo "▶ 初始化模块 [$MODULE] 于 $MODULE_DIR"
for layer in "${LAYERS[@]}"; do
  mkdir -p "$MODULE_DIR/$layer"
done
# 仓储接口的实现在 infrastructure 层需单独子目录
mkdir -p "$MODULE_DIR/infrastructure/persistence"

write_if_absent() {
  local path="$1"; shift
  if [[ -e "$path" ]]; then
    echo "  ⏭  已存在, 跳过: ${path#"$BACKEND_ROOT/"}"
  else
    cat > "$path"
    echo "  ✅ 创建: ${path#"$BACKEND_ROOT/"}"
  fi
}

# --- controller ---
write_if_absent "$MODULE_DIR/controller/${PREFIX}Controller.java" <<EOF
package com.jianai.$MODULE.controller;

import com.jianai.common.result.Result;
import com.jianai.$MODULE.application.${PREFIX}ApplicationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * ${PREFIX} 接入层。
 * 约束: 只做参数校验与路由, 禁止业务逻辑; 禁止直接调用 Repository。
 */
@RestController
@RequestMapping("/api/v1/${MODULE}")
@RequiredArgsConstructor
public class ${PREFIX}Controller {

    private final ${PREFIX}ApplicationService ${MODULE}ApplicationService;

    // TODO: 按 OpenAPI 契约补充接口
}
EOF

# --- application ---
write_if_absent "$MODULE_DIR/application/${PREFIX}ApplicationService.java" <<EOF
package com.jianai.$MODULE.application;

import com.jianai.$MODULE.domain.${PREFIX}Repository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * ${PREFIX} 应用层: 用例编排。
 * 约束: @Transactional 仅可标注在本层 public 方法上; 事务边界与用例对齐。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ${PREFIX}ApplicationService {

    private final ${PREFIX}Repository ${MODULE}Repository;

    // TODO: 实现用例; 每个 public 方法补 Javadoc
}
EOF

# --- domain ---
write_if_absent "$MODULE_DIR/domain/${PREFIX}.java" <<EOF
package com.jianai.$MODULE.domain;

/**
 * ${PREFIX} 领域实体。
 * 约束: 本层禁止任何框架依赖(org.springframework / com.baomidou / javax.servlet 等一律不允许)。
 */
public class ${PREFIX} {
    // TODO: 字段 + 业务规则方法
}
EOF

write_if_absent "$MODULE_DIR/domain/${PREFIX}Repository.java" <<EOF
package com.jianai.$MODULE.domain;

import java.util.Optional;

/**
 * ${PREFIX} 仓储接口(定义在 domain 层, 实现在 infrastructure 层)。
 * 依赖倒置: domain 定义抽象, infrastructure 提供实现。
 */
public interface ${PREFIX}Repository {
    Optional<${PREFIX}> findById(Long id);
    ${PREFIX} save(${PREFIX} entity);
}
EOF

# --- infrastructure ---
write_if_absent "$MODULE_DIR/infrastructure/persistence/${PREFIX}RepositoryImpl.java" <<EOF
package com.jianai.$MODULE.infrastructure.persistence;

import com.jianai.$MODULE.domain.${PREFIX};
import com.jianai.$MODULE.domain.${PREFIX}Repository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * ${PREFIX} 仓储实现。只依赖 domain, 禁止反向依赖 application。
 */
@Repository
public class ${PREFIX}RepositoryImpl implements ${PREFIX}Repository {

    @Override
    public Optional<${PREFIX}> findById(Long id) {
        throw new UnsupportedOperationException("TODO: 实现持久化");
    }

    @Override
    public ${PREFIX} save(${PREFIX} entity) {
        throw new UnsupportedOperationException("TODO: 实现持久化");
    }
}
EOF

echo "✅ 模块 [$MODULE] 脚手架完成 (四层: ${LAYERS[*]})"
echo "   下一步: 在 docs/api/openapi.yaml 登记接口契约, 再让 jianai-module-generator 填充实现"
