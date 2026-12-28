#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""payment 域端到端验证（对接已启动的本地后端 :8080）。

覆盖：
  A. 登录（顾客 / 店长）
  B. 创建预约时同事务生成支付单（NFR-09：要么都有，要么都无）
  C. 顾客查询本人支付单（payment:read 数据级）
  D. 顾客支付本人（payment:pay）→ PAID(2)
  E. 顾客无退款权限（payment:refund 接口级拦截 403）
  F. 店长退款（payment:refund）→ REFUNDED(4)
  G. 店长跨店操作支付单（数据级 5006）
  H. 支付网关回调入口（admin 内部，演示异步回调形态）
"""
import json
import sys
import os
import time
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
    自动换下一个候选时段重试，直到成功（返回 id, appointmentNo）。"""
    for d, start in candidate_slots(store=store, barber=barber, service=service):
        _, p = call("POST", "/api/v1/appointments", token=token,
                    body={"storeId": store, "barberId": barber,
                          "serviceId": service, "appointmentDate": d, "startTime": start})
        if p.get("code") == 200:
            return p["data"]["id"], p["data"]["appointmentNo"]
    raise RuntimeError("创建预约失败：候选时段全部冲突")


# ==================== A. 登录 ====================
print("=== A. 登录 ===")
customer = login("customer01", "customer123")
manager = login("manager01", "manager123")
admin = login("admin", "admin123")
check("顾客/店长/管理员登录成功", all([customer, manager, admin]))

# ==================== B. 同事务生成支付单 ====================
print("\n=== B. 创建预约 → 同事务支付单 (NFR-09) ===")
aid, ano = create(customer)
_, gp = call("GET", "/api/v1/payments?appointmentId=%s" % aid, token=customer)
pay = gp.get("data") or {}
check("预约创建后支付单立即可查（同事务原子性）", gp.get("code") == 200 and pay.get("id"),
      "paymentId=%s" % pay.get("id"))
check("支付单初始状态 CREATED(1)", pay.get("status") == 1, "status=%s" % pay.get("status"))
check("支付单金额 > 0", float(pay.get("amount") or 0) > 0, "amount=%s" % pay.get("amount"))
check("支付单关联 appointmentId 正确", pay.get("appointmentId") == aid)
pid = pay.get("id")

# ==================== C. 数据级读范围 ====================
print("\n=== C. payment:read 数据级范围 ===")
_, gcross = call("GET", "/api/v1/payments?appointmentId=%s" % aid, token=manager)
# manager01 属 store1；该预约 store1，应可读
check("本店店长可读支付单", gcross.get("code") == 200, "code=%s" % gcross.get("code"))

# ==================== D. 顾客支付 ====================
print("\n=== D. 顾客支付本人 → PAID(2) ===")
_, pp = call("POST", "/api/v1/payments/%s/pay" % pid, token=customer)
check("顾客支付本人 200", pp.get("code") == 200, "code=%s" % pp.get("code"))
check("支付后状态 PAID(2)", (pp.get("data") or {}).get("status") == 2,
      "status=%s" % (pp.get("data") or {}).get("status"))
check("paidAt 已回填", bool((pp.get("data") or {}).get("paidAt")),
      "paidAt=%s" % (pp.get("data") or {}).get("paidAt"))

# ==================== E. 顾客无退款权限（接口级）====================
print("\n=== E. 顾客无 payment:refund 权限 → 403 ===")
_, e1 = call("POST", "/api/v1/payments/%s/refund" % pid, token=customer)
check("顾客退款被接口级拦截 code=403", e1.get("code") == 403, "body=%s" % e1)

# ==================== F. 店长退款 → REFUNDED(4) ====================
print("\n=== F. 店长退款 → REFUNDED(4) ===")
_, rf = call("POST", "/api/v1/payments/%s/refund" % pid, token=manager)
check("店长退款 200", rf.get("code") == 200, "code=%s" % rf.get("code"))
check("退款后状态 REFUNDED(4)", (rf.get("data") or {}).get("status") == 4,
      "status=%s" % (rf.get("data") or {}).get("status"))
check("refundAmount 回填=原金额",
      (rf.get("data") or {}).get("refundAmount") == pay.get("amount"),
      "refundAmount=%s" % (rf.get("data") or {}).get("refundAmount"))

# ==================== G. 店长跨店操作支付单 ====================
print("\n=== G. 店长跨店支付单 → 5006 ===")
aid2, _ = create(customer, store=2, barber=4, service=1)  # store2 预约
_, gp2 = call("GET", "/api/v1/payments?appointmentId=%s" % aid2, token=customer)
pid2 = (gp2.get("data") or {}).get("id")
_, e2 = call("POST", "/api/v1/payments/%s/refund" % pid2, token=manager)  # manager 仅 store1
check("店长跨店退款被数据级拦截 code=5006", e2.get("code") == 5006, "body=%s" % e2)

# ==================== H. 支付网关回调入口 ====================
print("\n=== H. 支付网关回调（admin 内部）===")
aid3, _ = create(customer)
_, gp3 = call("GET", "/api/v1/payments?appointmentId=%s" % aid3, token=customer)
pid3 = (gp3.get("data") or {}).get("id")
_, cb = call("POST", "/api/v1/payments/callback?appointmentId=%s&success=true" % aid3, token=admin)
check("admin 回调 success=true → PAID(2)", (cb.get("code") == 200 and
      (call("GET", "/api/v1/payments?appointmentId=%s" % aid3, token=customer)[1]
       .get("data") or {}).get("status") == 2), "body=%s" % cb)

# ==================== 汇总 ====================
print("\n================ 汇总 ================")
passed = sum(1 for _, c, _ in results if c)
total = len(results)
print("结果: %d/%d 通过" % (passed, total))
for name, c, detail in results:
    if not c:
        print("  [FAIL] %s -> %s" % (name, detail))
sys.exit(0 if passed == total else 1)
