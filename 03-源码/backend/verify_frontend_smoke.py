#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""前端 dev server(5173) ↔ 后端(8080) 真实联调冒烟。

模拟浏览器行为：
  * 浏览器从 Vite(:5173) 加载 SPA 壳（GET /），再由 JS 以
    Origin: http://localhost:5173 直接跨域调用后端(:8080)。
  * 本脚本在每个请求注入 Origin: http://localhost:5173，并断言后端
    回显 Access-Control-Allow-Origin，验证 CORS 链路真实可用。
  * 业务链路：登录 → 查可约 → 创建预约 → 店长确认/开始/完成
    → 顾客支付 → 顾客评价（完整生命周期 + 支付 + 评价）。

与 verify_*.py 的区别：这里不绕过 CORS，而是专门验证 CORS 已放行，
且请求路径与前端 http.js（VITE_API_BASE=http://localhost:8080）一致。
"""
import json
import sys
import os
import urllib.request
import urllib.error
from datetime import date, timedelta

# 直连 localhost，绕过系统代理（http_proxy/https_proxy 会拦截 127.0.0.1）
os.environ["no_proxy"] = "localhost,127.0.0.1"
os.environ["NO_PROXY"] = "localhost,127.0.0.1"
urllib.request.install_opener(
    urllib.request.build_opener(urllib.request.ProxyHandler({})))

FRONTEND = "http://localhost:5173"
BACKEND = "http://localhost:8080"
ORIGIN = "http://localhost:5173"   # 浏览器加载 SPA 后，XHR 自动带上的源
results = []


def call(method, path, token=None, body=None, base=BACKEND, raw=False):
    """发请求；返回 (status, json_body, headers)。raw=True 时 json_body 为文本。"""
    url = base + path
    data = None
    headers = {"Accept": "application/json", "Origin": ORIGIN}
    if body is not None:
        data = json.dumps(body).encode("utf-8")
        headers["Content-Type"] = "application/json"
    if token:
        headers["Authorization"] = "Bearer " + token
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=15) as r:
            txt = r.read().decode("utf-8")
            return r.status, (txt if raw else json.loads(txt)), r.headers
    except urllib.error.HTTPError as e:
        txt = e.read().decode("utf-8", "ignore")
        try:
            return e.code, (txt if raw else json.loads(txt)), e.headers
        except Exception:
            return e.code, (txt if raw else {}), e.headers


def check(name, cond, detail=""):
    results.append((name, cond, detail))
    print("[%s] %s%s" % ("PASS" if cond else "FAIL", name,
                          ("  -> " + detail) if detail else ""))


def cors_ok(headers, where):
    ao = headers.get("Access-Control-Allow-Origin")
    check("%s 回显 CORS 头" % where, ao == ORIGIN,
          "Access-Control-Allow-Origin=%r" % ao)


def login(username, password):
    _, p, h = call("POST", "/api/v1/auth/login",
                   body={"username": username, "password": password})
    tok = (p.get("data") or {}).get("token")
    assert tok, "登录失败 %s: %s" % (username, p)
    cors_ok(h, "登录")
    return tok


def candidate_slots(token=None, store=1, barber=1, service=1):
    for off in range(40, 400):
        d = (date.today() + timedelta(days=off)).isoformat()
        _, p, _ = call("GET",
                       "/api/v1/appointments/available-slots"
                       "?storeId=%d&barberId=%d&serviceId=%d&date=%s"
                       % (store, barber, service, d))
        for s in (p.get("data") or {}).get("slots") or []:
            yield d, s["start"]


def create(token, store=1, barber=1, service=1):
    for d, start in candidate_slots(store=store, barber=barber, service=service):
        _, p, _ = call("POST", "/api/v1/appointments", token=token,
                       body={"storeId": store, "barberId": barber,
                             "serviceId": service, "appointmentDate": d,
                             "startTime": start})
        if p.get("code") == 200:
            return p["data"]["id"]
    raise RuntimeError("创建预约失败：候选时段全部冲突")


# ==================== 0. SPA 壳（Vite :5173）====================
print("=== 0. 前端 SPA 壳 (Vite :5173) ===")
# 浏览器对页面导航发的是 Accept: text/html（同源、无 Origin）；
# Vite 仅在 text/html 时回退 index.html，带 Accept: application/json 会 404。
_spa_req = urllib.request.Request(
    FRONTEND + "/", headers={"Accept": "text/html"})
try:
    with urllib.request.urlopen(_spa_req, timeout=15) as _r:
        _html = _r.read().decode("utf-8")
        _st = _r.status
except urllib.error.HTTPError as _e:
    _st, _html = _e.code, _e.read().decode("utf-8", "ignore")
check("Vite 返回 SPA 入口 HTML",
      _st == 200 and "<div id=\"app\">" in _html and "剪爱" in _html,
      "status=%s len=%d" % (_st, len(_html)))

# ==================== 1. CORS 预检（OPTIONS）====================
print("\n=== 1. CORS 预检 OPTIONS /api/v1/auth/login ===")
req = urllib.request.Request(
    BACKEND + "/api/v1/auth/login", method="OPTIONS",
    headers={"Origin": ORIGIN,
             "Access-Control-Request-Method": "POST",
             "Access-Control-Request-Headers": "content-type,authorization"})
try:
    with urllib.request.urlopen(req, timeout=15) as r:
        st, hd = r.status, r.headers
except urllib.error.HTTPError as e:
    st, hd = e.code, e.headers
check("预检返回 2xx", 200 <= st < 300, "status=%s" % st)
cors_ok(hd, "预检")

# ==================== 2. 登录三角色 ====================
print("\n=== 2. 登录（顾客/店长/管理员）===")
customer = login("customer01", "customer123")
manager = login("manager01", "manager123")
admin = login("admin", "admin123")
check("三角色登录成功", all([customer, manager, admin]))

# ==================== 3. 浏览（可预约技师 / 可约时段）====================
print("\n=== 3. 浏览可预约资源（带 Origin）===")
_, bk, hbk = call("GET", "/api/v1/barbers/bookable?storeId=1", token=customer)
cors_ok(hbk, "查可预约技师")
check("可预约技师列表 200", bk.get("code") == 200 and
      isinstance(bk.get("data"), list), "code=%s" % bk.get("code"))

aid = create(customer)
check("顾客创建预约成功（CORS 下）", aid is not None)
_, gp, hgp = call("GET", "/api/v1/payments?appointmentId=%s" % aid, token=customer)
cors_ok(hgp, "查支付单")
pay_id = (gp.get("data") or {}).get("id")
check("支付单已随预约自动创建", pay_id is not None, "payId=%s" % pay_id)

# ==================== 4. 生命周期 → COMPLETED ====================
print("\n=== 4. 店长驱动 预约 → COMPLETED(3) ===")
for act in ("confirm", "start-service", "complete"):
    _, r, hr = call("POST", "/api/v1/appointments/%s/%s" % (aid, act),
                    token=manager)
    cors_ok(hr, "预约动作 %s" % act)
    assert r.get("code") == 200, "%s 失败: %s" % (act, r)
check("预约到达 COMPLETED(3)",
      (r.get("data") or {}).get("status") == 3,
      "status=%s" % (r.get("data") or {}).get("status"))

# ==================== 5. 支付 ====================
print("\n=== 5. 顾客支付（CORS 下 /{id}/pay）===")
_, pr, hpr = call("POST", "/api/v1/payments/%s/pay" % pay_id, token=customer,
                  body={"gateway": "MOCK", "tradeNo": "smoke-%d" % aid})
cors_ok(hpr, "支付")
check("支付成功 code=200", pr.get("code") == 200, "code=%s" % pr.get("code"))
check("支付单状态变为 PAID", (pr.get("data") or {}).get("status") == 2,
      "status=%s" % (pr.get("data") or {}).get("status"))

# ==================== 6. 评价（FR-06，需 COMPLETED）====================
print("\n=== 6. 顾客评价（CORS 下 /api/v1/reviews）===")
_, br, hbr = call("GET", "/api/v1/barbers/1", token=manager)
rating_before = (br.get("data") or {}).get("rating")
_, cr, hcr = call("POST", "/api/v1/reviews", token=customer,
                  body={"appointmentId": aid, "score": 5,
                        "content": "联调冒烟：剪得很满意"})
cors_ok(hcr, "评价")
check("顾客评价 200", cr.get("code") == 200, "code=%s" % cr.get("code"))
_, br2, _ = call("GET", "/api/v1/barbers/1", token=manager)
rating_after = (br2.get("data") or {}).get("rating")
check("技师评分被聚合更新（1~5）",
      isinstance(rating_after, (int, float)) and 1 <= rating_after <= 5,
      "before=%s after=%s" % (rating_before, rating_after))

# ==================== 汇总 ====================
print("\n================ 联调冒烟汇总 ================")
passed = sum(1 for _, c, _ in results if c)
total = len(results)
print("结果: %d/%d 通过" % (passed, total))
for name, c, detail in results:
    if not c:
        print("  [FAIL] %s -> %s" % (name, detail))
sys.exit(0 if passed == total else 1)
