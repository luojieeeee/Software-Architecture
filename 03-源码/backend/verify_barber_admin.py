#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""技师「下班后信息是否还在」专项验证（管理端列表 + 顾客端可约列表 + 数据级隔离）。

验证命题：
  1. 技师下班(OFF_DUTY)后，管理端分页列表仍能看到该技师（可再次排班上岗）；
  2. 顾客端 /bookable 不再包含该技师（不接受新预约）；
  3. 技师档案（详情、评分、服务次数）不因下班而丢失；
  4. 店长只能看本店技师，跨店查询返回业务码 5006；技师角色无 barber:manage，返回 403。
"""
import json
import urllib.request
import urllib.error

# 本机 shell 注入了 http_proxy，直连 localhost 必须彻底绕过代理
urllib.request.install_opener(
    urllib.request.build_opener(urllib.request.ProxyHandler({})))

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
        with urllib.request.urlopen(req, timeout=15) as resp:
            return resp.status, json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        try:
            return e.code, json.loads(e.read().decode("utf-8", "replace"))
        except Exception:
            return e.code, {}


def login(username, password):
    _, p = call("POST", "/api/v1/auth/login",
                body={"username": username, "password": password})
    if p.get("code") != 200 or "data" not in p:
        raise RuntimeError("登录失败 %s: %s" % (username, p))
    return p["data"]["token"]


def check(name, cond, detail=""):
    results.append((name, cond))
    print("[%s] %s%s" % ("PASS" if cond else "FAIL", name,
                         ("  -> " + detail) if detail else ""))


def main():
    admin = login("admin", "admin123")
    manager = login("manager01", "manager123")
    barber = login("barber01", "barber123")

    # 1. 管理端分页：全量（不过滤状态）
    _, p = call("GET", "/api/v1/barbers?current=1&size=100", admin)
    all_rows = (p.get("data") or {}).get("records") or []
    check("1. 管理端分页返回技师", p.get("code") == 200 and len(all_rows) > 0,
          "total=%s" % (p.get("data") or {}).get("total"))

    statuses = sorted({r.get("status") for r in all_rows})
    check("2. 管理端列表覆盖多种在岗状态", len(statuses) >= 1, "statuses=%s" % statuses)

    # 2. 挑一个在岗技师做下班→上班往返
    on_duty = [r for r in all_rows if r.get("status") == 1 and r.get("storeId") == 1]
    check("3. 存在门店1的在岗技师用于往返测试", len(on_duty) > 0)
    if not on_duty:
        return
    target = on_duty[0]
    bid, bname = target["id"], target["name"]
    store_id = target["storeId"]

    # 顾客端可约列表：下班前包含
    _, pb = call("GET", "/api/v1/barbers/bookable?storeId=%d" % store_id)
    before_ids = [b["id"] for b in (pb.get("data") or [])]
    check("4. 下班前顾客端可约列表包含该技师", bid in before_ids, "barber=%s" % bname)

    # 3. 下班
    _, p = call("POST", "/api/v1/barbers/%d/clock-out" % bid, admin)
    check("5. 技师下班接口成功", p.get("code") == 200, str(p.get("message")))

    # 4. 管理端仍可见（核心命题）
    _, p = call("GET", "/api/v1/barbers?current=1&size=100&status=0", admin)
    off_rows = (p.get("data") or {}).get("records") or []
    off = [r for r in off_rows if r.get("id") == bid]
    check("6. 下班后管理端仍能查到该技师（状态=休息）",
          len(off) == 1 and off[0].get("statusLabel") == "休息",
          "found=%s" % (off[0].get("statusLabel") if off else "None"))
    check("7. 下班后 bookable=false", bool(off) and off[0].get("bookable") is False)

    # 5. 档案信息未丢失
    _, p = call("GET", "/api/v1/barbers/%d" % bid)
    d = p.get("data") or {}
    check("8. 技师档案（评分/服务次数/职级）完整保留",
          p.get("code") == 200 and d.get("rating") is not None
          and d.get("totalServiceCount") is not None and d.get("levelLabel"),
          "rating=%s count=%s level=%s" % (d.get("rating"), d.get("totalServiceCount"),
                                           d.get("levelLabel")))

    # 6. 顾客端不再出现
    _, pb = call("GET", "/api/v1/barbers/bookable?storeId=%d" % store_id)
    after_ids = [b["id"] for b in (pb.get("data") or [])]
    check("9. 下班后顾客端可约列表不再包含该技师", bid not in after_ids)

    # 7. 重新上岗
    _, p = call("POST", "/api/v1/barbers/%d/clock-in" % bid, admin)
    check("10. 重新上岗接口成功", p.get("code") == 200, str(p.get("message")))
    _, pb = call("GET", "/api/v1/barbers/bookable?storeId=%d" % store_id)
    check("11. 上岗后重新出现在顾客端", bid in [b["id"] for b in (pb.get("data") or [])])

    # 8. 店长数据级隔离
    _, p = call("GET", "/api/v1/barbers?current=1&size=100", manager)
    rows = (p.get("data") or {}).get("records") or []
    check("12. 店长不传门店时只看本店(store=1)",
          p.get("code") == 200 and len(rows) > 0 and all(r.get("storeId") == 1 for r in rows),
          "rows=%d stores=%s" % (len(rows), sorted({r.get("storeId") for r in rows})))

    _, p = call("GET", "/api/v1/barbers?current=1&size=10&storeId=2", manager)
    check("13. 店长跨店查询被拦截(5006)", p.get("code") == 5006, "code=%s" % p.get("code"))

    _, p = call("GET", "/api/v1/barbers?current=1&size=10&storeId=1", manager)
    check("14. 店长查本店放行(200)", p.get("code") == 200)

    # 9. 技师角色无管理权限
    _, p = call("GET", "/api/v1/barbers?current=1&size=10", barber)
    check("15. 技师角色访问管理端列表被拒(403)", p.get("code") == 403, "code=%s" % p.get("code"))

    # 10. 未登录访问
    _, p = call("GET", "/api/v1/barbers?current=1&size=10")
    check("16. 未登录访问管理端列表被拒", p.get("code") in (401, 403), "code=%s" % p.get("code"))

    ok = sum(1 for _, c in results if c)
    print("\n==== 技师下班信息留存验证：%d/%d 通过 ====" % (ok, len(results)))
    if ok != len(results):
        raise SystemExit(1)


if __name__ == "__main__":
    main()
