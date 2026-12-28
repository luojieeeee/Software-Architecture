#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""review 域（FR-06 技师评价）端到端验证（对接已启动的本地后端 :8080）。

覆盖：
  A. 登录（顾客 / 店长 / 管理员）
  B. 完整生命周期预约 → COMPLETED(3)
  C. 顾客对已完成预约评价 → 200，聚合更新技师评分
  D. 重复评价（同预约）→ 400 业务错误「该预约已评价」
  E. 对非已完成预约评价 → 400
  F. 评分越界（0 / 6）→ 400 入参校验
  G. 店长按本店技师查评价（数据级）
  H. 店长跨店查评价 → 5006
"""
import json
import sys
import os
import urllib.request
import urllib.error
from datetime import date, timedelta

# 本地校验脚本直连 localhost，彻底绕过系统代理（http_proxy/https_proxy）
os.environ["no_proxy"] = "localhost,127.0.0.1"
os.environ["NO_PROXY"] = "localhost,127.0.0.1"
urllib.request.install_opener(urllib.request.build_opener(urllib.request.ProxyHandler({})))

BASE = "http://localhost:8080"
results = []


def call(method, path, token=None, body=None):
    url = BASE + path
    data = None
    headers = {"Accept": "application/json"}
    if body is not None:
        data = json.dumps(body).encode("utf-8")
        headers["Content-Type"] = "application/json"
    if token:
        headers["Authorization"] = "Bearer " + token
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=15) as r:
            return r.status, json.loads(r.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        try:
            return e.code, json.loads(e.read().decode("utf-8"))
        except Exception:
            return e.code, {}


def check(name, cond, detail=""):
    results.append((name, cond, detail))
    print("[%s] %s%s" % ("PASS" if cond else "FAIL", name,
                          ("  -> " + detail) if detail else ""))


def login(username, password):
    _, p = call("POST", "/api/v1/auth/login",
                body={"username": username, "password": password})
    tok = (p.get("data") or {}).get("token")
    assert tok, "登录失败 %s: %s" % (username, p)
    return tok


def candidate_slots(token=None, store=1, barber=1, service=1):
    """生成候选 (date, start) 对，覆盖未来大量日期的全部可约时段，
    供 create 在 1001（历史脏数据 / 并发脚本占用）时换档重试。"""
    for off in range(40, 400):
        d = (date.today() + timedelta(days=off)).isoformat()
        _, p = call("GET",
                    "/api/v1/appointments/available-slots"
                    "?storeId=%d&barberId=%d&serviceId=%d&date=%s" % (store, barber, service, d))
        slots = (p.get("data") or {}).get("slots") or []
        for s in slots:
            yield d, s["start"]


def create(token, store=1, barber=1, service=1):
    """创建预约；若所选时段因历史脏数据或并发脚本占用（1001）冲突，
    自动换下一个候选时段重试，直到成功（返回 appointment id）。"""
    for d, start in candidate_slots(store=store, barber=barber, service=service):
        _, p = call("POST", "/api/v1/appointments", token=token,
                    body={"storeId": store, "barberId": barber,
                          "serviceId": service, "appointmentDate": d, "startTime": start})
        if p.get("code") == 200:
            return p["data"]["id"]
    raise RuntimeError("创建预约失败：候选时段全部冲突")


# ==================== A. 登录 ====================
print("=== A. 登录 ===")
customer = login("customer01", "customer123")
manager = login("manager01", "manager123")
admin = login("admin", "admin123")
check("顾客/店长/管理员登录成功", all([customer, manager, admin]))

# ==================== B. 生命周期 → COMPLETED ====================
print("\n=== B. 预约 → COMPLETED(3) ===")
aid = create(customer)
for act in ("confirm", "start-service", "complete"):
    _, r = call("POST", "/api/v1/appointments/%s/%s" % (aid, act), token=manager)
    assert r.get("code") == 200, "%s 失败: %s" % (act, r)
check("预约到达 COMPLETED(3)", (r.get("data") or {}).get("status") == 3,
      "status=%s" % (r.get("data") or {}).get("status"))

# ==================== C. 顾客评价 + 聚合更新评分 ====================
print("\n=== C. 顾客评价 → 聚合更新技师评分 ===")
_, br = call("GET", "/api/v1/barbers/1", token=manager)
rating_before = (br.get("data") or {}).get("rating")
_, cr = call("POST", "/api/v1/reviews", token=customer,
             body={"appointmentId": aid, "score": 5, "content": "剪得很满意，技师手法专业"})
check("顾客评价 200", cr.get("code") == 200, "code=%s" % cr.get("code"))
check("返回评价含 appointmentId/score",
      (cr.get("data") or {}).get("appointmentId") == aid and
      (cr.get("data") or {}).get("score") == 5, str(cr.get("data"))[:120])
_, br2 = call("GET", "/api/v1/barbers/1", token=manager)
rating_after = (br2.get("data") or {}).get("rating")
check("技师评分被聚合更新（仍为 1~5 数值）",
      isinstance(rating_after, (int, float)) and 1 <= rating_after <= 5,
      "before=%s after=%s" % (rating_before, rating_after))

# ==================== D. 重复评价 → 400 ====================
print("\n=== D. 重复评价（同预约）→ 400 ===")
_, d1 = call("POST", "/api/v1/reviews", token=customer,
             body={"appointmentId": aid, "score": 4, "content": "再来一次"})
check("重复评价被拒 业务码 BAD_REQUEST", d1.get("code") == 400, "body=%s" % d1)

# ==================== E. 非已完成预约评价 → 400 ====================
print("\n=== E. 对非已完成预约评价 → 400 ===")
aid2 = create(customer)  # PENDING
_, e1 = call("POST", "/api/v1/reviews", token=customer,
             body={"appointmentId": aid2, "score": 5, "content": "提前评价"})
check("PENDING 预约评价被拒 400", e1.get("code") == 400, "body=%s" % e1)

# ==================== F. 评分越界 → 400 ====================
print("\n=== F. 评分越界（0 / 6）→ 400 入参校验 ===")
_, c3 = call("POST", "/api/v1/reviews", token=customer,
             body={"appointmentId": aid2, "score": 0, "content": "0 分"})
_, c6 = call("POST", "/api/v1/reviews", token=customer,
             body={"appointmentId": aid2, "score": 6, "content": "6 分"})
check("score=0 被拒（@Min(1)）", c3.get("code") == 400, "body=%s" % c3)
check("score=6 被拒（@Max(5)）", c6.get("code") == 400, "body=%s" % c6)

# ==================== G. 店长查本店评价 ====================
print("\n=== G. 店长按本店技师查评价（数据级）===")
_, lr = call("GET", "/api/v1/reviews?barberId=1", token=manager)
reviews = lr.get("data") or []
check("店长查本店技师评价 200 且含刚提交评价",
      lr.get("code") == 200 and any(x.get("appointmentId") == aid for x in reviews),
      "count=%s" % len(reviews))

# ==================== H. 店长跨店 → 5006 ====================
print("\n=== H. 店长跨店查评价 → 5006 ===")
_, e2 = call("GET", "/api/v1/reviews?barberId=4", token=manager)  # barber4 属 store2
check("店长跨店查评价被数据级拦截 code=5006", e2.get("code") == 5006, "body=%s" % e2)

# ==================== 汇总 ====================
print("\n================ 汇总 ================")
passed = sum(1 for _, c, _ in results if c)
total = len(results)
print("结果: %d/%d 通过" % (passed, total))
for name, c, detail in results:
    if not c:
        print("  [FAIL] %s -> %s" % (name, detail))
sys.exit(0 if passed == total else 1)
