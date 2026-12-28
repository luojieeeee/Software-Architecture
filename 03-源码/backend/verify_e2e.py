#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""剪爱后端端到端验证脚本（对接已启动的本地后端 :8080）。
修正：每次创建预约使用不同的空闲时段，避免三层防超卖误判冲突。"""
import json
import sys
import urllib.request
import urllib.error
from datetime import date, timedelta

BASE = "http://localhost:8080"
ACCOUNTS = {
    "admin":      ("admin",      "admin123"),
    "manager01":  ("manager01",  "manager123"),
    "barber01":   ("barber01",   "barber123"),
    "customer01": ("customer01", "customer123"),
}

results = []
used_dates = set()  # 已占用日期（每天只建一条，规避同槽冲突）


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
        with urllib.request.urlopen(req, timeout=15) as resp:
            return resp.status, json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read().decode("utf-8", "replace"))


def login(username, password):
    _, p = call("POST", "/api/v1/auth/login",
                body={"username": username, "password": password})
    if p.get("code") != 200 or "data" not in p:
        raise RuntimeError("登录失败 %s: %s" % (username, p))
    return p["data"]["token"]


def find_free_slot(store=1, barber=1, service=1):
    """返回一个尚未被本脚本占用、且有可约时段的 (date, startTime)。
    从第 120 天起扫描，避开历次验证脚本已污染的近期日期。"""
    for off in range(120, 200):
        d = (date.today() + timedelta(days=off)).isoformat()
        if d in used_dates:
            continue
        _, p = call("GET",
                    "/api/v1/appointments/available-slots"
                    "?storeId=%d&barberId=%d&serviceId=%d&date=%s" % (store, barber, service, d))
        slots = (p.get("data") or {}).get("slots") or []
        if slots:
            used_dates.add(d)
            return d, slots[0]["start"]
    raise RuntimeError("未找到可约时段")


def check(name, cond, detail=""):
    results.append((name, cond, detail))
    print("[%s] %s%s" % ("PASS" if cond else "FAIL",
                          name, ("  -> " + detail) if detail else ""))


def create(token, store=1, barber=1, service=1, d=None, start=None):
    """创建预约；若所选时段因历史脏数据冲突（1001），自动换下一个空闲日重试。"""
    last = None
    for _ in range(15):
        if d is None:
            d, start = find_free_slot(store, barber, service)
        _, p = call("POST", "/api/v1/appointments", token=token,
                    body={"storeId": store, "barberId": barber,
                          "serviceId": service, "appointmentDate": d,
                          "startTime": start})
        if p.get("code") == 200:
            return p
        last = p
        d = None  # 触发下次换日重试
    raise RuntimeError("create 连续失败: %s" % last)


def main():
    print("=== A. 公开接口：可约时段查询 ===")
    d0, s0 = find_free_slot()
    code, p = call("GET",
                   "/api/v1/appointments/available-slots"
                   "?storeId=1&barberId=1&serviceId=1&date=" + d0)
    check("公开查询 available-slots 返回 200", code == 200 and p.get("code") == 200)

    print("\n=== B. 四角色登录 ===")
    tokens = {}
    for role, (u, pw) in ACCOUNTS.items():
        try:
            tokens[role] = login(u, pw)
            check("%s 登录成功" % role, True, "token 长度=%d" % len(tokens[role]))
        except Exception as e:
            check("%s 登录成功" % role, False, str(e))

    print("\n=== C. 顾客创建预约（memberId 由 JWT 派生）===")
    cp = create(tokens["customer01"])
    check("顾客创建预约 200", cp.get("code") == 200, "code=%s" % cp.get("code"))
    aid = (cp.get("data") or {}).get("id")
    check("返回预约 id 非空", aid is not None, "id=%s" % aid)
    check("新建预约状态 PENDING(0)", (cp.get("data") or {}).get("status") == 0)

    print("\n=== D. 【关键修复】PENDING 预约标记爽约 ===")
    code, p = call("POST", "/api/v1/appointments/%s/no-show" % aid,
                   token=tokens["manager01"])
    check("PENDING→NO_SHOW 返回 200", code == 200 and p.get("code") == 200,
          "http=%s code=%s" % (code, p.get("code")))
    check("爽约后状态 NO_SHOW(5)", (p.get("data") or {}).get("status") == 5)

    print("\n=== E. CONFIRMED 预约标记爽约 ===")
    cp2 = create(tokens["customer01"])
    aid2 = (cp2.get("data") or {}).get("id")
    _, cf = call("POST", "/api/v1/appointments/%s/confirm" % aid2, token=tokens["manager01"])
    check("确认后状态 CONFIRMED(1)", (cf.get("data") or {}).get("status") == 1,
          "code=%s status=%s" % (cf.get("code"), (cf.get("data") or {}).get("status")))
    code, pns = call("POST", "/api/v1/appointments/%s/no-show" % aid2, token=tokens["manager01"])
    check("CONFIRMED→NO_SHOW 返回 200 且状态 5",
          pns.get("code") == 200 and (pns.get("data") or {}).get("status") == 5)

    print("\n=== F. 【关键修复】取消接口 reason 走请求体（支持中文）===")
    cp3 = create(tokens["customer01"])
    aid3 = (cp3.get("data") or {}).get("id")
    code, pc = call("POST", "/api/v1/appointments/%s/cancel" % aid3,
                    token=tokens["manager01"],
                    body={"reason": "顾客临时有事改约时间（中文测试）"})
    check("中文 reason 经 body 取消 返回 200", code == 200 and pc.get("code") == 200,
          "http=%s code=%s" % (code, pc.get("code")))
    check("取消后状态 CANCELED(4)", (pc.get("data") or {}).get("status") == 4)

    print("\n=== G. 完整生命周期 PENDING→CONFIRMED→IN_SERVICE→COMPLETED ===")
    cp4 = create(tokens["customer01"])
    aid4 = (cp4.get("data") or {}).get("id")
    st = []
    for act in ("confirm", "start-service", "complete"):
        _, r = call("POST", "/api/v1/appointments/%s/%s" % (aid4, act),
                    token=tokens["manager01"])
        st.append((act, (r.get("data") or {}).get("status"), r.get("code")))
    ok = (st[0][1] == 1 and st[1][1] == 2 and st[2][1] == 3 and all(x[2] == 200 for x in st))
    check("生命周期状态 1→2→3 且全 200", ok, str(st))

    print("\n=== H. RBAC 第②层：接口级权限（顾客无 confirm 权限应被拦截）===")
    cp5 = create(tokens["customer01"])
    aid5 = (cp5.get("data") or {}).get("id")
    code, p = call("POST", "/api/v1/appointments/%s/confirm" % aid5, token=tokens["customer01"])
    # 本系统约定：鉴权拒绝返回 HTTP 200 + 业务码 403（非 HTTP 403）
    check("顾客 confirm 被接口级拦截（业务码 403）", p.get("code") == 403,
          "http=%s body=%s" % (code, p))

    print("\n=== I. RBAC 第③层：数据级范围（技师跨店读 → 5006）===")
    code, p = call("GET", "/api/v1/appointments/%s" % aid5, token=tokens["barber01"])
    check("技师跨店读被数据级拦截 code=5006", p.get("code") == 5006, "code=%s" % p.get("code"))

    print("\n=== J. RBAC 第③层：店长跨店操作 → 5006 ===")
    cp6 = create(tokens["customer01"], store=2, barber=4, service=1)
    aid6 = (cp6.get("data") or {}).get("id")
    code, p = call("POST", "/api/v1/appointments/%s/confirm" % aid6, token=tokens["manager01"])
    check("店长跨店 confirm 被数据级拦截 code=5006", p.get("code") == 5006, "code=%s" % p.get("code"))

    print("\n================ 汇总 ================")
    passed = sum(1 for _, ok, _ in results if ok)
    for name, ok, detail in results:
        print("  [%s] %s" % ("PASS" if ok else "FAIL", name))
    print("\n结果: %d/%d 通过" % (passed, len(results)))
    sys.exit(0 if passed == len(results) else 1)


if __name__ == "__main__":
    main()
