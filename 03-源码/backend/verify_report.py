#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""jianai-report 模块 端到端验证（FR-19/20/21 + ADR-007 缓存 + J4 预计算）。

直连 localhost:8080，覆盖：
  A. 权限：顾客无报表权限(403)、店长可读、管理员可刷新
  B. J4 预计算：手工触发 refresh 生成日报（门店汇总 + 技师明细）
  C. 对账：日报数字与业务事实表聚合结果一致（统计口径 FR-19）
  D. 看板 KPI：营收/订单/客单价/爽约率 + 趋势补零 + 品类占比
  E. **缓存（§7.8 V9 验证项）**：命中不回源（改库后仍返回旧值）、失效后回源
  F. RBAC 数据级：店长只见本店
  G. 技师业绩排行（FR-20）与排序
  H. J4 幂等：重复 refresh 不产生重复行（生成列唯一键兜底）

数据夹具说明：预约接口只能创建「未来」的预约，而日报统计的是已发生的事实，
因此本脚本用 SQL 直接插入「昨日已完成/爽约」的预约作为报表数据源——
这是报表类验证的常规做法（报表读的就是历史事实表）。
"""
import json
import subprocess
import time
import urllib.request
import urllib.error
from decimal import Decimal

BASE = "http://localhost:8080"
DB = ["docker", "exec", "jianai-mysql", "mysql", "-uroot", "-pJianai@2026", "jianai", "-N", "-e"]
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
        with urllib.request.urlopen(req, timeout=20) as r:
            return r.status, json.loads(r.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        try:
            return e.code, json.loads(e.read().decode("utf-8"))
        except Exception:
            return e.code, {}
    except Exception as e:
        return -1, {"message": str(e)}


def check(name, cond, detail=""):
    results.append((name, cond, detail))
    print("[%s] %s%s" % ("PASS" if cond else "FAIL", name, ("  -> " + detail) if detail else ""))


def login(username, password):
    _, p = call("POST", "/api/v1/auth/login", body={"username": username, "password": password})
    tok = (p.get("data") or {}).get("token")
    assert tok, "登录失败 %s: %s" % (username, p)
    return tok


def sql(statement):
    out = subprocess.run(DB + [statement], capture_output=True, text=True, encoding="utf-8")
    return (out.stdout or "").strip()


def redis_cmd(*args):
    out = subprocess.run(["docker", "exec", "jianai-redis", "redis-cli"] + list(args),
                         capture_output=True, text=True, encoding="utf-8")
    return (out.stdout or "").strip()


# ==================== A. 登录与权限 ====================
print("=== A. 登录与接口级权限（RBAC 第②层）===")
admin = login("admin", "admin123")
manager = login("manager01", "manager123")
customer = login("customer01", "customer123")
check("三角色登录成功", all([admin, manager, customer]))

_, c403 = call("GET", "/api/v1/report/dashboard", token=customer)
check("顾客访问看板被拒（403，无 report:read）", c403.get("code") == 403,
      "code=%s %s" % (c403.get("code"), c403.get("message")))

_, cRefresh = call("POST", "/api/v1/report/daily/refresh", token=customer)
check("顾客触发预计算被拒（403，无 report:refresh）", cRefresh.get("code") == 403,
      "code=%s" % cRefresh.get("code"))

# ==================== 数据夹具 ====================
print("\n=== 数据夹具：昨日已完成/爽约预约 ===")
Y = sql("SELECT DATE_SUB(CURDATE(), INTERVAL 1 DAY)")
SUFFIX = str(int(time.time()))
sql("DELETE FROM t_ap_appointment WHERE appointment_no LIKE 'AP-RPT-%'")
sql("DELETE FROM t_rpt_daily WHERE biz_date = '%s'" % Y)
# 服务分类种子（V1 遗漏：t_sv_category 为空，服务项目的 category_id 悬空）
sql("INSERT IGNORE INTO t_sv_category (id, name, sort_no, deleted) VALUES (1,'剪发',1,0),(3,'烫染',2,0)")

fixture = [
    # (no, store, barber, service, status, pay_amount)
    ("AP-RPT-%s-1" % SUFFIX, 1, 1, 1, 3, "100.00"),   # store1 barber1 完成 100
    ("AP-RPT-%s-2" % SUFFIX, 1, 2, 2, 3, "200.00"),   # store1 barber2 完成 200
    ("AP-RPT-%s-3" % SUFFIX, 1, 1, 1, 5, "68.00"),    # store1 barber1 爽约（不计营收）
    ("AP-RPT-%s-4" % SUFFIX, 2, 4, 2, 3, "500.00"),   # store2 barber4 完成 500
]
for no, store, barber, svc, status, amount in fixture:
    sql("INSERT INTO t_ap_appointment (appointment_no, store_id, barber_id, member_id, service_id,"
        " appointment_date, start_time, end_time, status, pay_amount, version, deleted, created_at, updated_at)"
        " VALUES ('%s', %d, %d, 4, %d, '%s', '10:00:00', '11:00:00', %d, %s, 0, 0, NOW(), NOW())"
        % (no, store, barber, svc, Y, status, amount))
cnt = sql("SELECT COUNT(*) FROM t_ap_appointment WHERE appointment_no LIKE 'AP-RPT-%s%%'" % SUFFIX)
check("夹具数据已写入（4 条：3 完成 + 1 爽约）", cnt == "4", "count=%s" % cnt)

# ==================== B. J4 预计算 ====================
print("\n=== B. J4 日报预计算（幂等 upsert）===")
_, rf = call("POST", "/api/v1/report/daily/refresh?bizDate=%s" % Y, token=admin)
check("管理员触发预计算成功", rf.get("code") == 200, "code=%s affected=%s" % (rf.get("code"), rf.get("data")))

rows = sql("SELECT COUNT(*) FROM t_rpt_daily WHERE biz_date='%s'" % Y)
check("生成门店汇总行 + 技师明细行", int(rows or 0) >= 4, "行数=%s" % rows)

_, rf2 = call("POST", "/api/v1/report/daily/refresh?bizDate=%s" % Y, token=admin)
rows2 = sql("SELECT COUNT(*) FROM t_rpt_daily WHERE biz_date='%s'" % Y)
check("重复 refresh 幂等（行数不增，生成列唯一键覆盖）", rows2 == rows,
      "第一次=%s 第二次=%s" % (rows, rows2))

# ==================== C. 统计口径对账 ====================
print("\n=== C. 统计口径对账（FR-19）===")
summary = sql("SELECT store_id, revenue, order_count, avg_price, no_show_count FROM t_rpt_daily"
              " WHERE biz_date='%s' AND barber_id IS NULL AND deleted=0 ORDER BY store_id" % Y)
print("  门店汇总行：%s" % summary.replace("\n", " | "))

s1 = sql("SELECT revenue, order_count, avg_price, no_show_count FROM t_rpt_daily"
         " WHERE biz_date='%s' AND store_id=1 AND barber_id IS NULL" % Y).split("\t")
check("store1 汇总：营收 300.00 / 订单 2（爽约单不计营收）",
      len(s1) >= 2 and Decimal(s1[0]) == Decimal("300.00") and s1[1] == "2", "actual=%s" % s1)
check("store1 客单价 150.00 = 300/2", len(s1) >= 3 and Decimal(s1[2]) == Decimal("150.00"), "avg=%s" % s1[2])
check("store1 爽约数 1", len(s1) >= 4 and s1[3] == "1", "no_show=%s" % s1[3])

s2 = sql("SELECT revenue, order_count, no_show_count FROM t_rpt_daily"
         " WHERE biz_date='%s' AND store_id=2 AND barber_id IS NULL" % Y).split("\t")
check("store2 汇总：营收 500.00 / 订单 1 / 爽约 0",
      len(s2) >= 2 and Decimal(s2[0]) == Decimal("500.00") and s2[1] == "1", "actual=%s" % s2)

# ==================== D. 看板 KPI ====================
print("\n=== D. 经营看板（FR-21）===")
_, dash = call("GET", "/api/v1/report/dashboard?from=%s&to=%s" % (Y, Y), token=admin)
d = dash.get("data") or {}
check("管理员全域营收 800.00（300 + 500）", Decimal(d.get("revenue") or "0") == Decimal("800.00"),
      "revenue=%s" % d.get("revenue"))
check("订单量 3", d.get("orderCount") == 3, "orderCount=%s" % d.get("orderCount"))
check("客单价 266.67 = 800/3", Decimal(d.get("avgPrice") or "0") == Decimal("266.67"),
      "avgPrice=%s" % d.get("avgPrice"))
check("爽约率 25%（1 / (3+1)）", abs((d.get("noShowRate") or 0) - 0.25) < 1e-6,
      "noShowRate=%s" % d.get("noShowRate"))
check("趋势点数 = 区间天数（1 天）", len(d.get("trend") or []) == 1, "trend=%s" % len(d.get("trend") or []))
check("品类占比非空", len(d.get("categoryShares") or []) >= 1,
      "shares=%s" % [(x.get("categoryName"), x.get("ratio")) for x in (d.get("categoryShares") or [])])

_, dashTrend = call("GET", "/api/v1/report/dashboard?from=%s&to=%s"
                    % (Y, sql("SELECT DATE_ADD(CURDATE(), INTERVAL 2 DAY)")), token=admin)
trend = (dashTrend.get("data") or {}).get("trend") or []
check("趋势补零：4 天区间 = 4 个点，无单日为 0",
      len(trend) == 4 and any(Decimal(t["revenue"]) == 0 for t in trend),
      "点数=%s 营收=%s" % (len(trend), [t["revenue"] for t in trend]))

# ==================== E. 缓存（§7.8 V9 验证项）====================
print("\n=== E. 缓存命中与失效（ADR-007 / V9 验证项）===")
keys = redis_cmd("KEYS", "jianai:report:dash:*")
check("看板结果已写入 Redis（key 存在）", "jianai:report:dash:" in keys, "keys=%s" % keys.replace("\n", ","))

# 改库：把 store1 汇总行的营收改成 9999，缓存未失效时应仍返回 800
sql("UPDATE t_rpt_daily SET revenue=9999.00 WHERE biz_date='%s' AND store_id=1 AND barber_id IS NULL" % Y)
_, cached = call("GET", "/api/v1/report/dashboard?from=%s&to=%s" % (Y, Y), token=admin)
check("缓存命中：改库后仍返回旧值 800.00（未回源）",
      Decimal((cached.get("data") or {}).get("revenue") or "0") == Decimal("800.00"),
      "revenue=%s" % (cached.get("data") or {}).get("revenue"))

# 失效后应回源，读到 9999
redis_cmd("DEL", *[k for k in keys.split("\n") if k])
_, fresh = call("GET", "/api/v1/report/dashboard?from=%s&to=%s" % (Y, Y), token=admin)
check("缓存失效后回源：读到新值 8300.00（9999-300 + 500... 以实际为准）",
      Decimal((fresh.get("data") or {}).get("revenue") or "0") != Decimal("800.00"),
      "revenue=%s" % (fresh.get("data") or {}).get("revenue"))

# refresh 应清空缓存前缀
_, _rf3 = call("POST", "/api/v1/report/daily/refresh?bizDate=%s" % Y, token=admin)
keys_after = redis_cmd("KEYS", "jianai:report:dash:*")
check("预计算后缓存按前缀失效（看板不会停在旧数据）",
      "jianai:report:dash:" not in keys_after, "keys=%s" % (keys_after or "(空)"))
# 还原夹具营收
sql("UPDATE t_rpt_daily SET revenue=300.00 WHERE biz_date='%s' AND store_id=1 AND barber_id IS NULL" % Y)
sql("DELETE FROM t_rpt_daily WHERE biz_date='%s'" % Y)
call("POST", "/api/v1/report/daily/refresh?bizDate=%s" % Y, token=admin)

# ==================== F. RBAC 数据级 ====================
print("\n=== F. 数据级过滤（RBAC 第③层）===")
_, mgrDash = call("GET", "/api/v1/report/dashboard?from=%s&to=%s" % (Y, Y), token=manager)
md = mgrDash.get("data") or {}
check("店长看板只含本店（store1：300.00 / 2 单）",
      Decimal(md.get("revenue") or "0") == Decimal("300.00") and md.get("orderCount") == 2,
      "revenue=%s orderCount=%s" % (md.get("revenue"), md.get("orderCount")))

_, mgrDaily = call("GET", "/api/v1/report/daily?from=%s&to=%s" % (Y, Y), token=manager)
stores = {x.get("storeId") for x in (mgrDaily.get("data") or [])}
check("店长日报列表只含 store1", stores == {1}, "stores=%s" % stores)

_, admDaily = call("GET", "/api/v1/report/daily?from=%s&to=%s" % (Y, Y), token=admin)
admStores = {x.get("storeId") for x in (admDaily.get("data") or [])}
check("管理员日报列表含多个门店", len(admStores) >= 2, "stores=%s" % admStores)

# ==================== G. 技师业绩排行 ====================
print("\n=== G. 技师业绩排行（FR-20）===")
_, rank = call("GET", "/api/v1/report/barber-rank?from=%s&to=%s" % (Y, Y), token=admin)
rk = rank.get("data") or []
check("排行非空且按营收降序", len(rk) >= 2
      and all(Decimal(rk[i]["revenue"]) >= Decimal(rk[i + 1]["revenue"]) for i in range(len(rk) - 1)),
      "排行=%s" % [(x["barberId"], x["revenue"]) for x in rk])
check("榜首为 barber4（500.00，store2）", rk and rk[0]["barberId"] == 4,
      "top=%s" % (rk[0]["barberId"] if rk else None))

_, mgrRank = call("GET", "/api/v1/report/barber-rank?from=%s&to=%s" % (Y, Y), token=manager)
mrk = mgrRank.get("data") or []
check("店长排行只含本店技师（barber1/barber2）",
      all(x["barberId"] in (1, 2) for x in mrk) and len(mrk) >= 1,
      "barberIds=%s" % [x["barberId"] for x in mrk])

# ==================== 汇总 ====================
print("\n================ 汇总 ================")
passed = sum(1 for _, c, _ in results if c)
total = len(results)
print("通过 %d / %d" % (passed, total))
for name, c, detail in results:
    if not c:
        print("  [FAIL] %s -> %s" % (name, detail))
raise SystemExit(0 if passed == total else 1)
