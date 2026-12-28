# -*- coding: utf-8 -*-
"""剪爱(Jian.Ai) · 工程结构校验脚本

校验当前工程是否符合《开发架构视图 V2》的目录与分层规范, 并做基础依赖方向检查。
用法:
    python scripts/check-structure.py [project-root]

退出码: 0 = 通过; 1 = 存在违规。

设计目标: 既能当开发自检, 也能挂 CI / pre-commit, 把"结构约束"变成可执行的检查。
无第三方依赖。
"""
import os
import re
import sys

# ---- 期望结构定义(与 SKILL.md §4.1 严格一致) ----
BASE_PKG = os.path.join("backend", "src", "main", "java", "com", "jianai")
MODULES = ["store", "barber", "appointment", "member", "service", "queue", "report"]
LAYERS = ["controller", "application", "domain", "infrastructure"]

REQUIRED_COMMON = [
    os.path.join(BASE_PKG, "common", "result", "Result.java"),
    os.path.join(BASE_PKG, "common", "exception", "BizException.java"),
    os.path.join(BASE_PKG, "common", "exception", "GlobalExceptionHandler.java"),
]
REQUIRED_ROOT_FILES = [
    os.path.join("backend", "pom.xml"),
    os.path.join("frontend", "package.json"),
    ".gitignore",
    ".env.example",
    "docker-compose.yml",
    os.path.join("backend", "src", "main", "resources", "application-dev.yml"),
    os.path.join("backend", "src", "main", "resources", "application-test.yml"),
    os.path.join("backend", "src", "main", "resources", "application-prod.yml"),
]
FRONTEND_VIEW_DIRS = [os.path.join("frontend", "src", "views", m) for m in MODULES]
FRONTEND_API_DIRS = [os.path.join("frontend", "src", "api", m) for m in MODULES]

# 分层依赖白名单(依赖方向: controller -> application -> domain <- infrastructure)
ALLOWED_DEPS = {
    "controller":     {"application", "domain", "common"},
    "application":    {"domain", "common"},
    "domain":         {"common"},
    "infrastructure": {"domain", "common"},
}
# domain 层禁止引入的框架前缀
FORBIDDEN_IN_DOMAIN = [
    "org.springframework", "com.baomidou", "javax.servlet",
    "jakarta.servlet", "org.apache.ibatis", "com.rabbitmq",
]

GITIGNORE_MUST = ["target/", "node_modules/", "dist/", ".env"]

MULTI_MODULES = [
    "jianai-common", "jianai-store", "jianai-service", "jianai-barber",
    "jianai-appointment", "jianai-member", "jianai-queue", "jianai-report",
    "jianai-app",
]
MULTI_LAYER_MODULES = [
    "jianai-store", "jianai-service", "jianai-barber", "jianai-appointment",
    "jianai-member", "jianai-queue", "jianai-report",
]

errors = []
warnings = []


def rel(p):
    return p.replace("\\", "/")


def check_exists(root, relpaths, kind):
    for rp in relpaths:
        if not os.path.exists(os.path.join(root, rp)):
            errors.append(f"缺少{kind}: {rel(rp)}")


def scan_layering(root):
    """扫描后端 Java 文件, 校验分层依赖方向与 domain 层框架依赖。"""
    pkg_root = os.path.join(root, BASE_PKG)
    if not os.path.isdir(pkg_root):
        errors.append(f"找不到后端源码根: {rel(BASE_PKG)}")
        return 0
    checked = 0
    for module in MODULES:
        for layer in LAYERS:
            layer_dir = os.path.join(pkg_root, module, layer)
            if not os.path.isdir(layer_dir):
                continue
            for dirpath, _, files in os.walk(layer_dir):
                for f in files:
                    if not f.endswith(".java"):
                        continue
                    checked += 1
                    p = os.path.join(dirpath, f)
                    src = open(p, encoding="utf-8").read()
                    # 提取 com.jianai.<module>.<layer> 形式的 import
                    for m in re.findall(r"import\s+com\.jianai\.(\w+)\.(\w+)\.", src):
                        tgt_module, tgt_layer = m
                        if tgt_layer not in LAYERS:
                            continue  # 指向 common 等, 忽略
                        if tgt_layer not in ALLOWED_DEPS[layer]:
                            errors.append(
                                f"{rel(p)}: 层 [{layer}] 非法依赖 [{tgt_layer}] "
                                f"(允许: {sorted(ALLOWED_DEPS[layer])})"
                            )
                    if layer == "domain":
                        for bad in FORBIDDEN_IN_DOMAIN:
                            if bad in src:
                                errors.append(
                                    f"{rel(p)}: domain 层禁止引入框架 [{bad}]"
                                )
    return checked


def check_gitignore(root):
    gi = os.path.join(root, ".gitignore")
    if not os.path.exists(gi):
        return
    content = open(gi, encoding="utf-8").read()
    for need in GITIGNORE_MUST:
        if need not in content:
            warnings.append(f".gitignore 未忽略: {need}")


def check_no_plaintext_secret(root):
    """粗略扫描配置文件是否含明文密码/密钥。"""
    res_dir = os.path.join(root, "backend", "src", "main", "resources")
    if not os.path.isdir(res_dir):
        return
    pattern = re.compile(r"(password|secret|accesskey|token)\s*:\s*(?!\$\{)([^\s#]+)", re.I)
    for f in os.listdir(res_dir):
        if not f.endswith((".yml", ".yaml", ".properties")):
            continue
        p = os.path.join(res_dir, f)
        for lineno, line in enumerate(open(p, encoding="utf-8"), 1):
            m = re.match(r"^\s*(password|secret|accesskey|token)\s*:\s*(.*?)\s*(?:#.*)?$", line, re.I)
            if m and not m.group(2).startswith("${"):
                errors.append(f"{rel(p)}:{lineno}: 疑似明文密钥 → 请改用 ${{ENV_VAR}}")


def check_multi_module_structure(root, backend_root):
    """校验当前交付工程的 Maven 多模块布局。"""
    backend_root = os.path.abspath(backend_root)
    source_root = os.path.dirname(backend_root)
    project_root = os.path.dirname(source_root)
    frontend_root = os.path.join(source_root, "frontend")
    gitignore = os.path.join(project_root, ".gitignore")

    if not os.path.isdir(frontend_root):
        frontend_root = os.path.join(root, "frontend")
        project_root = root
        gitignore = os.path.join(project_root, ".gitignore")

    parent_pom = os.path.join(backend_root, "pom.xml")
    if not os.path.isfile(parent_pom):
        errors.append(f"缺少 Maven 父 POM: {rel(parent_pom)}")
        declared_modules = []
    else:
        pom_text = open(parent_pom, encoding="utf-8").read()
        declared_modules = re.findall(r"<module>\s*([^<]+?)\s*</module>", pom_text)
        for module in declared_modules:
            if module not in MULTI_MODULES:
                errors.append(f"父 POM 声明了未纳入结构检查的模块: {module}")

    for module in MULTI_MODULES:
        module_root = os.path.join(backend_root, module)
        if not os.path.isfile(os.path.join(module_root, "pom.xml")):
            errors.append(f"缺少 Maven 模块 POM: {rel(os.path.join(module_root, 'pom.xml'))}")
        if not os.path.isdir(os.path.join(module_root, "src", "main", "java")):
            errors.append(f"缺少 Java 源码目录: {rel(os.path.join(module_root, 'src', 'main', 'java'))}")
        if module not in declared_modules:
            errors.append(f"父 POM 未声明模块: {module}")

    for module in MULTI_LAYER_MODULES:
        package_root = os.path.join(
            backend_root, module, "src", "main", "java", "com", "jianai", module.removeprefix("jianai-")
        )
        for layer in LAYERS:
            layer_dir = os.path.join(package_root, layer)
            if not os.path.isdir(layer_dir):
                errors.append(f"缺少模块层目录: {rel(layer_dir)}")

    app_root = os.path.join(backend_root, "jianai-app", "src", "main")
    check_exists(backend_root, [
        os.path.join("jianai-common", "src", "main", "java", "com", "jianai", "common", "result", "Result.java"),
        os.path.join("jianai-common", "src", "main", "java", "com", "jianai", "common", "exception", "BizException.java"),
        os.path.join("jianai-common", "src", "main", "java", "com", "jianai", "common", "exception", "GlobalExceptionHandler.java"),
        os.path.join("jianai-app", "src", "main", "java", "com", "jianai", "app", "JianAiApplication.java"),
        os.path.join("jianai-app", "src", "main", "resources", "application.yml"),
    ], "后端文件")
    if not os.path.isdir(os.path.join(app_root, "resources", "db", "migration")):
        errors.append("缺少 Flyway 迁移目录: jianai-app/src/main/resources/db/migration")
    if not os.path.isfile(os.path.join(frontend_root, "package.json")):
        errors.append(f"缺少前端 package.json: {rel(os.path.join(frontend_root, 'package.json'))}")
    if not os.path.isdir(os.path.join(frontend_root, "src", "views", "customer")):
        errors.append("缺少顾客端视图目录: frontend/src/views/customer")
    if not os.path.isdir(os.path.join(frontend_root, "src", "views", "admin")):
        errors.append("缺少员工端视图目录: frontend/src/views/admin")

    if os.path.isfile(gitignore):
        content = open(gitignore, encoding="utf-8").read()
        for need in GITIGNORE_MUST:
            if need not in content:
                warnings.append(f".gitignore 未忽略: {need}")
    else:
        warnings.append(f"未找到 .gitignore: {rel(gitignore)}")

    for dirpath, _, files in os.walk(backend_root):
        if os.path.basename(dirpath) != "resources":
            continue
        for filename in files:
            if not filename.endswith((".yml", ".yaml", ".properties")):
                continue
            path = os.path.join(dirpath, filename)
            for lineno, line in enumerate(open(path, encoding="utf-8"), 1):
                match = re.match(r"^\s*(password|secret|accesskey|token)\s*:\s*(.*?)\s*(?:#.*)?$", line, re.I)
                if match and not match.group(2).startswith("${"):
                    errors.append(f"{rel(path)}:{lineno}: 疑似明文密钥 → 请改用 ${{ENV_VAR}}")

    return len(MULTI_MODULES)


def main():
    root = sys.argv[1] if len(sys.argv) > 1 else "."
    print(f"▶ 校验工程结构: {os.path.abspath(root)}")

    multi_module_backend = next((
        candidate for candidate in (
            os.path.join(root, "backend"),
            os.path.join(root, "03-源码", "backend"),
        ) if os.path.isfile(os.path.join(candidate, "pom.xml"))
    ), None)
    if multi_module_backend:
        checked = check_multi_module_structure(root, multi_module_backend)
        print(f"  已检查 Maven 模块: {checked} 个")
        if warnings:
            print("⚠️  警告:")
            for warning in warnings:
                print("  -", warning)
        if errors:
            print(f"❌ 结构校验未通过, 共 {len(errors)} 项:")
            for error in errors:
                print("  -", error)
            sys.exit(1)
        print("✅ 结构校验通过 (Maven 模块 + 四层业务包 + 前后端入口 + 配置与迁移)")
        return

    check_exists(root, [BASE_PKG], "后端包根")
    check_exists(root, REQUIRED_COMMON, "公共类")
    check_exists(root, REQUIRED_ROOT_FILES, "根文件")

    for module in MODULES:
        for layer in LAYERS:
            d = os.path.join(root, BASE_PKG, module, layer)
            if not os.path.isdir(d):
                errors.append(f"缺少模块层目录: {rel(os.path.join(BASE_PKG, module, layer))}")

    check_exists(root, FRONTEND_VIEW_DIRS, "前端 views 目录")
    check_exists(root, FRONTEND_API_DIRS, "前端 api 目录")

    checked = scan_layering(root)
    check_gitignore(root)
    check_no_plaintext_secret(root)

    print(f"  已扫描 Java 文件: {checked} 个")
    if warnings:
        print("⚠️  警告:")
        for w in warnings:
            print("  -", w)
    if errors:
        print(f"❌ 结构校验未通过, 共 {len(errors)} 项:")
        for e in errors:
            print("  -", e)
        sys.exit(1)
    print("✅ 结构校验通过 (7 模块 × 4 层 + 前端目录 + 配置 + 依赖方向)")


if __name__ == "__main__":
    main()
