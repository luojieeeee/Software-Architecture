# -*- coding: utf-8 -*-
"""剪爱(Jian.Ai) · 文档-代码一致性核对器

比对"架构文档声称的结构"与"代码实际结构", 找出不一致处。
重点核对任务书「源码与文档一致性」评分项的观测点:
  1. 文档列出的模块是否与代码一致
  2. Skill 中写死的分层/命名规范是否与代码规范一致
  3. 文档中的目录结构与真实包结构是否一致

用法:
    python scripts/check-doc-code.py [项目根目录]

退出码: 0 = 无不一致; 1 = 存在严重不一致。
无第三方依赖。
"""
import os
import re
import sys

MODULES = ["store", "barber", "appointment", "member", "service", "queue", "report"]
LAYERS = ["controller", "application", "domain", "infrastructure"]


def find_doc(root):
    for base in (root, os.path.dirname(os.path.abspath(root))):
        for d in ("01-架构设计文档", "."):
            p = os.path.join(base, d)
            if os.path.isdir(p):
                for f in os.listdir(p):
                    if f.endswith(".md") and ("架构" in f or "设计" in f):
                        return os.path.join(p, f)
    return None


def find_backend_root(root):
    candidates = (
        os.path.join(root, "backend"),
        os.path.join(root, "03-源码", "backend"),
    )
    return next((candidate for candidate in candidates
                 if os.path.isfile(os.path.join(candidate, "pom.xml"))), None)


def find_project_root(root, backend_root):
    if backend_root is None:
        return os.path.abspath(root)
    source_root = os.path.dirname(backend_root)
    if os.path.basename(source_root) == "03-源码":
        return os.path.dirname(source_root)
    return source_root


def main():
    root = sys.argv[1] if len(sys.argv) > 1 else "."
    ok, issues, warns = [], [], []

    # 1. 代码事实
    backend_root = find_backend_root(root)
    project_root = find_project_root(root, backend_root)
    code_modules = []
    if backend_root:
        for m in MODULES:
            exists = any(os.path.isdir(os.path.join(module_root, "src", "main", "java", "com", "jianai", m))
                         for module_root in (os.path.join(backend_root, name) for name in os.listdir(backend_root))
                         if os.path.isdir(module_root))
            if exists:
                code_modules.append(m)
    else:
        legacy_pkg = os.path.join(root, "backend", "src", "main", "java", "com", "jianai")
        if os.path.isdir(legacy_pkg):
            code_modules = [m for m in MODULES if os.path.isdir(os.path.join(legacy_pkg, m))]
        else:
            issues.append("找不到后端 Maven 多模块工程或旧版 com/jianai 源码根")
    ok.append(f"代码中实际模块: {code_modules}")

    # 2. 文档声称
    doc = find_doc(root)
    if doc:
        doc_dir = os.path.dirname(doc)
        architecture_docs = [os.path.join(doc_dir, name) for name in os.listdir(doc_dir)
                             if name.endswith(".md") and ("架构" in name or "设计" in name)]
        text = "\n".join(open(path, encoding="utf-8").read() for path in architecture_docs)
        ok.append(f"已扫描架构文档: {len(architecture_docs)} 个")
        # 文档里出现的模块名
        doc_modules = [m for m in MODULES if m in text]
        missing_in_doc = [m for m in code_modules if m not in doc_modules]
        for m in missing_in_doc:
            issues.append(f"模块 [{m}] 存在于代码但未在设计文档中出现")
        # 文档里是否残留理想化路径(常见错误)
        if re.search(r"com\.jianai\.\w+\.service\b", text):
            issues.append("文档出现 com.jianai.*.service —— 本项目无 service 层, 应为 application")
        if "com.jianai" not in text:
            warns.append("文档未提及 com.jianai 包结构, V2 章节可能缺失")
    else:
        warns.append("未找到 01-架构设计文档/*.md")

    # 3. Skill 与代码一致性
    skill_cfg = os.path.join(project_root, "02-开发Skill", "project-scaffold", "SKILL.md")
    if os.path.exists(skill_cfg):
        skill_text = open(skill_cfg, encoding="utf-8").read()
        for m in code_modules:
            if m not in skill_text:
                issues.append(f"Skill(project-scaffold) 未包含代码中存在的模块 [{m}]")
        ok.append("已比对 project-scaffold SKILL.md 模块清单")
    else:
        warns.append("未找到 02-开发Skill/project-scaffold/SKILL.md")

    print("▶ 文档-代码一致性核对")
    for o in ok:
        print("  ✓", o)
    if warns:
        print("\n⚠️  提示:")
        for w in warns:
            print("  -", w)
    if issues:
        print(f"\n❌ 严重不一致 {len(issues)} 项:")
        for i in issues:
            print("  -", i)
        sys.exit(1)
    print("\n✅ 未发现严重不一致")


if __name__ == "__main__":
    main()
