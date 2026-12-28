#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""jianai-queue 模块 + appointment->MQ->queue 异步链路 端到端验证。

直连 localhost:8080，覆盖：
  A. 公开/登录
  B. 排队签到 checkin（票号 A0xx、seqNo 递增）
  C. 队列查询 getQueue（store/barber 数据级过滤）
  D. 叫号 call / 跳过 skip（含「跳过 2 次自动 SKIPPED」状态机）
  E. RBAC 第②③层：顾客无 call 权限(403)、店长跨店(5006)、技师跨技师(403)
  F. 异步链路：appointment.startService 经 RabbitMQ 触发 queue 自动入队
"""
import json
import urllib.request
import urllib.error
from datetime import date, timedelta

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

def find_free_slot(token, store=1, barber=1, service=1):
    for off in range(40, 400):
        d = (date.today() + timedelta(days=off)).isoformat()
        _, p = call("GET", "/api/v1/appointments/available-slots?storeId=%d&barberId=%d&serviceId=%d&date=%s" % (store, barber, service, d))
        slots = (p.get("data") or {}).get("slots") or []
        if slots:
            return d, slots[0]["start"]
    raise RuntimeError("未找到可约时段")


def candidate_slots(store=1, barber=1, service=1):
    """生成候选 (date, start) 对，覆盖未来大量日期的全部可约时段，
    供 create_appointment 在 1001（历史脏数据 / 并发脚本占用）时换档重试。"""
    for off in range(40, 400):
        d = (date.today() + timedelta(days=off)).isoformat()
        _, p = call("GET", "/api/v1/appointments/available-slots?storeId=%d&barberId=%d&serviceId=%d&date=%s" % (store, barber, service, d))
        slots = (p.get("data") or {}).get("slots") or []
        for s in slots:
            yield d, s["start"]


def create_appointment(token, store=1, barber=1, service=1):
    """创建预约；若时段冲突（1001）自动换下一个候选时段重试。返回 (id, appointmentNo)。"""
    for d, start in candidate_slots(store=store, barber=barber, service=service):
        _, p = call("POST", "/api/v1/appointments", token=token,
                    body={"storeId": store, "barberId": barber,
                          "serviceId": service, "appointmentDate": d, "startTime": start})
        if p.get("code") == 200:
            return p["data"]["id"], p["data"]["appointmentNo"]
    raise RuntimeError("创建预约失败：候选时段全部冲突")


# ==================== A. 登录 ====================
print("=== A. 登录四角色 ===")
admin = login("admin", "admin123")
manager = login("manager01", "manager123")
barber = login("barber01", "barber123")
customer = login("customer01", "customer123")
check("四角色登录成功", all([admin, manager, barber, customer]))

# ==================== B. 排队签到 ====================
print("\n=== B. 签到入队（票号 A0xx / seqNo 递增）===")
_, c1 = call("POST", "/api/v1/queue/checkin", token=manager,
             body={"storeId": 1, "barberId": 1, "memberId": 4, "appointmentNo": None})
check("店长签到成功 200", c1.get("code") == 200, str(c1)[:120])
tid1 = (c1.get("data") or {}).get("id")
tno1 = (c1.get("data") or {}).get("ticketNo")
_, c2 = call("POST", "/api/v1/queue/checkin", token=manager,
             body={"storeId": 1, "barberId": 1, "memberId": 4})
tid2 = (c2.get("data") or {}).get("id")
tno2 = (c2.get("data") or {}).get("ticketNo")
check("票号格式 A0xx", bool(tno1) and tno1[0] == "A" and tno1[1:].isdigit(), "tno1=%s" % tno1)
check("seqNo 递增 (tno2 > tno1)", int(tno2[1:]) == int(tno1[1:]) + 1, "%s -> %s" % (tno1, tno2))

# 散客签到（memberId 空）
_, cw = call("POST", "/api/v1/queue/checkin", token=barber,
             body={"storeId": 2, "barberId": 4, "memberId": None})
wid = (cw.get("data") or {}).get("id")
check("散客(技师代登记)签到成功", cw.get("code") == 200 and wid is not None, str(cw)[:120])

# ==================== C. 队列查询（数据级过滤）====================
print("\n=== C. 队列查询（store/barber 过滤）===")
_, q_mgr = call("GET", "/api/v1/queue?storeId=1", token=manager)
mgr_ids = [(x.get("id")) for x in (q_mgr.get("data") or [])]
check("店长查本店队列含刚签到票", tid1 in mgr_ids and tid2 in mgr_ids, "ids=%s" % mgr_ids)

_, q_br = call("GET", "/api/v1/queue?storeId=1", token=barber)
# 技师(barberId=4, storeId=2) 查 storeId=1 应被强制改写成本店(2)，且只含本人(barberId=4)票
br_data = q_br.get("data") or []
br_all_mine = all(x.get("barberId") == 4 for x in br_data)
check("技师查队列被强制限定本人(barberId=4)", br_all_mine, "barber sees %s" % [(x.get("barberId")) for x in br_data])

# ==================== D. 叫号 / 跳过（状态机）====================
print("\n=== D. 叫号 call / 跳过 skip 状态机 ===")
_, call1 = call("POST", "/api/v1/queue/%s/call" % tid1, token=barber)  # barber 属 store2，tid1 属 store1 -> 应 5006
# 用店长(本店)叫号才合法
_, call1 = call("POST", "/api/v1/queue/%s/call" % tid1, token=manager)
check("店长叫号 -> CALLING(2)", (call1.get("data") or {}).get("status") == 2, str(call1)[:120])
_, sk1 = call("POST", "/api/v1/queue/%s/skip" % tid1, token=manager)
check("第1次跳过 -> 回 WAITING(1), skipCount=1", (sk1.get("data") or {}).get("status") == 1 and (sk1.get("data") or {}).get("skipCount") == 1, str(sk1)[:120])
_, ca2 = call("POST", "/api/v1/queue/%s/call" % tid1, token=manager)
_, sk2 = call("POST", "/api/v1/queue/%s/skip" % tid1, token=manager)
check("第2次跳过 -> SKIPPED(5) 终态", (sk2.get("data") or {}).get("status") == 5, str(sk2)[:120])

# ==================== E. RBAC 第②③层 ====================
print("\n=== E. RBAC 数据级 / 接口级 ===")
# 顾客无 queue:call 权限
_, e1 = call("POST", "/api/v1/queue/%s/call" % tid2, token=customer)
check("顾客无 call 权限 -> 业务码 403", (e1.get("code") == 403), "body=%s" % e1)
# 店长跨店操作 store2 的散客票 wid
_, e2 = call("POST", "/api/v1/queue/%s/call" % wid, token=manager)
check("店长跨店 -> 5006", (e2.get("code") == 5006), "body=%s" % e2)
# 技师操作同店但非本人(barberId!=4)的票 -> 403（先过店级，再过技师级）
_, cb = call("POST", "/api/v1/queue/checkin", token=admin,
             body={"storeId": 2, "barberId": 1, "memberId": 99})
cross_tid = (cb.get("data") or {}).get("id")
_, e3 = call("POST", "/api/v1/queue/%s/skip" % cross_tid, token=barber)
check("技师跨技师(同店) -> 403", (e3.get("code") == 403), "body=%s" % e3)

# ==================== F. 异步链路：appointment.startService -> MQ -> queue ====================
print("\n=== F. 异步链路 appointment 到店签到 -> 队列自动入队 ===")
appt_id, appt_no = create_appointment(customer, store=1, barber=1, service=1)
check("顾客创建预约成功", appt_id is not None, "no=%s" % appt_no)
# 确认（店长，本店）
_, cf = call("POST", "/api/v1/appointments/%s/confirm" % appt_id, token=manager)
check("店长确认预约 -> CONFIRMED(1)", (cf.get("data") or {}).get("status") == 1, str(cf)[:120])
# 到店签到（触发 queue.checkin 事件）
_, ss = call("POST", "/api/v1/appointments/%s/start-service" % appt_id, token=manager)
check("店长到店签到 -> IN_SERVICE(2)", (ss.get("data") or {}).get("status") == 2, str(ss)[:120])

import time
# 等待异步入队：事件先同事务落 t_mq_message，MessageRelayJob 每 5s 扫描补投，
# 再经 Listener 消费落库——端到端延迟 ≤ 2 个 Relay 周期，轮询最多 15s。
async_tickets = []
for _ in range(15):
    time.sleep(1)
    _, qa = call("GET", "/api/v1/queue?storeId=1", token=manager)
    async_tickets = [x for x in (qa.get("data") or []) if x.get("appointmentNo") == appt_no]
    if async_tickets:
        break
check("异步消费为预约生成排队号 (appointmentNo 命中)", len(async_tickets) >= 1,
      "命中=%s" % len(async_tickets))

# ==================== 汇总 ====================
print("\n================ 汇总 ================")
passed = sum(1 for _, c, _ in results if c)
total = len(results)
print("通过 %d / %d" % (passed, total))
for name, c, detail in results:
    if not c:
        print("  [FAIL] %s -> %s" % (name, detail))
raise SystemExit(0 if passed == total else 1)
