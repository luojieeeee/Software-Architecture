# -*- coding: utf-8 -*-
"""剪爱(Jian.Ai) · 分层架构依赖校验脚本

把《开发架构视图 V7》的架构约束变成可执行检查, 可挂 CI / Git pre-commit。

校验规则:
  R1 分层依赖方向: controller -> application -> domain <- infrastructure
  R2 domain 层禁止引入任何框架 (Spring / MyBatis / Servlet / RabbitMQ 等)
  R3 controller 层禁止直接调用 Repository, 且禁止 @Transactional
  R4 事务注解只允许出现在 application 层
  R5 禁止 System.out.println / printStackTrace
  R6 金额禁用 double/float 字段; 时间禁用 java.util.Date

用法:
    python scripts/check-layering.py [backend/src/main/java]
退出码: 0 = 通过; 1 = 存在违规。
无第三方依赖。
"""
import os
import re
import sys

# 本项目模块白名单(与 SKILL.md §4.1 一致)
MODULES = ["store", "barber", "appointment", "member", "service", "queue", "report"]
LAYERS = ["controller", "application", "domain", "infrastructure"]

ALLOWED_DEPS = {
    "controller":     {"controller", "application", "domain", "common"},
    "application":    {"application", "domain", "common"},
    "domain":         {"domain", "common"},
    "infrastructure": {"infrastructure", "domain", "common"},
}
FORBIDDEN_IN_DOMAIN = [
    "org.springframework", "com.baomidou", "javax.servlet", "jakarta.servlet",
    "org.apache.ibatis", "com.rabbitmq", "redis.clients",
]

errors = []
stats = {"files": 0}


def strip_comments_and_strings(src):
    """去除 Java 注释与字符串字面量, 避免把 Javadoc/字符串里提到的
    关键词(如"禁止 @Transactional"、示例代码)误判为真实代码。"""
    # 先去掉块注释 /* ... */
    src = re.sub(r"/\*.*?\*/", "", src, flags=re.S)
    # 去掉行注释 // ...
    src = re.sub(r"//[^\n]*", "", src)
    # 去掉字符串字面量 "..." 与字符 '...'
    src = re.sub(r'"(?:\\.|[^"\\])*"', '""', src)
    src = re.sub(r"'(?:\\.|[^'\\])*'", "''", src)
    return src


def parse_layer(path):
    """从路径解析 (module, layer)；不属于四层的返回 (None, None)。"""
    parts = re.split(r"[\\/]", path)
    for i, p in enumerate(parts):
        if p in MODULES and i + 1 < len(parts) and parts[i + 1] in LAYERS:
            return p, parts[i + 1]
    return None, None


def check_file(path):
    # 测试类通常与被测应用服务放在同一个 Java 包中，不能按生产代码分层依赖规则判断。
    normalized_path = path.replace("\\", "/")
    if "/src/test/" in normalized_path:
        return

    module, layer = parse_layer(path)
    if layer is None:
        return
    stats["files"] += 1
    raw = open(path, encoding="utf-8").read()
    # 校验只针对真实代码, 去除注释与字符串字面量
    src = strip_comments_and_strings(raw)
    rel = path.replace("\\", "/")

    # R1 依赖方向
    # 需区分三种情况, 否则会把合法的跨模块依赖误判为违规:
    #   a) 目标模块 == common        -> 共享模块, 任意层可依赖
    #   b) 目标模块 == 当前模块       -> 按 ALLOWED_DEPS 严格校验
    #   c) 目标模块 == 其他业务模块   -> 跨上下文映射, 只允许依赖其 domain 层
    for m in re.findall(r"import\s+com\.jianai\.(\w+)\.(\w+)\.", src):
        tgt_module, tgt_layer = m[0], m[1]
        if tgt_layer not in LAYERS:
            continue
        if tgt_module == "common":
            continue
        if tgt_module == module:
            if tgt_layer not in ALLOWED_DEPS[layer]:
                errors.append(f"[R1] {rel}: 层[{layer}] 非法依赖 层[{tgt_layer}] "
                              f"(允许 {sorted(ALLOWED_DEPS[layer])})")
        else:
            if tgt_layer != "domain":
                errors.append(f"[R1] {rel}: 层[{layer}] 跨模块依赖 {tgt_module}.{tgt_layer}，"
                              f"跨模块只允许依赖对方 domain 层（上下文映射）")

    # R2 domain 层禁框架
    if layer == "domain":
        for bad in FORBIDDEN_IN_DOMAIN:
            if bad in src:
                errors.append(f"[R2] {rel}: domain 层禁止引入框架 [{bad}]")

    # R3 controller 禁直连 Repository + 禁 @Transactional
    if layer == "controller":
        if re.search(r"\b\w+Repository\b", src):
            errors.append(f"[R3] {rel}: controller 层禁止直接依赖 Repository")
        if "@Transactional" in src:
            errors.append(f"[R3] {rel}: controller 层禁止标注 @Transactional")

    # R4 事务只在 application 层
    if "@Transactional" in src and layer in ("domain", "infrastructure"):
        errors.append(f"[R4] {rel}: @Transactional 只允许在 application 层")

    # R5 禁止 System.out / printStackTrace
    if "System.out.println" in src or "System.err.println" in src:
        errors.append(f"[R5] {rel}: 禁止 System.out/err.println, 请用 @Slf4j")
    if ".printStackTrace()" in src:
        errors.append(f"[R5] {rel}: 禁止 printStackTrace, 请用 log.error")

    # R6 金额/时间类型
    for field_type, field_name in re.findall(r"\b(double|float)\s+(\w+)\s*;", src):
        if re.search(r"amount|price|revenue|balance|cash|fee|money|cost|payment", field_name, re.I):
            errors.append(f"[R6] {rel}: 金额字段 [{field_name}] 禁止使用 {field_type}, 请用 BigDecimal")
    if re.search(r"import\s+java\.util\.Date\s*;", src):
        errors.append(f"[R6] {rel}: 禁止 java.util.Date, 时间请用 LocalDateTime")


def main():
    root = sys.argv[1] if len(sys.argv) > 1 else os.path.join("backend", "src", "main", "java")
    print(f"▶ 分层校验: {os.path.abspath(root)}")
    if not os.path.isdir(root):
        print(f"❌ 目录不存在: {root}")
        sys.exit(1)
    for dirpath, _, files in os.walk(root):
        for f in files:
            if f.endswith(".java"):
                check_file(os.path.join(dirpath, f))

    print(f"  已检查 Java 文件: {stats['files']} 个")
    if errors:
        print(f"❌ 架构约束校验未通过, 共 {len(errors)} 项:")
        for e in errors:
            print("  -", e)
        sys.exit(1)
    print("✅ 架构约束校验通过 (依赖方向 / domain 纯净 / 事务位置 / 编码规范)")


if __name__ == "__main__":
    main()
