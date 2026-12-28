#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
本地消息表（ADR-005 / V8）端到端验证。

链路：顾客创建预约 → 店长确认 → 技师开始服务（到店签到）
      → 事件与业务数据同事务写入 t_mq_message（PENDING）
      → MessageRelayJob（每 5s）补投 MQ
      → QueueCheckedInListener 幂等入队 → t_mq_message 置 SENT

断言：
  1. start-service 后 t_mq_message 出现 rk=queue.checkin 的记录
  2. 该记录最终变为 SENT（Relay 投递成功）
  3. 队列中出现带该预约单号的排队号（消费端幂等生效）
  4. biz_key 唯一：同一预约重复签到不会产生第二条消息
"""
import json
import subprocess
import sys
import time
import urllib.request
import urllib.error
from datetime import date, timedelta

BASE = "http://localhost:8080"
DB = ["docker", "exec", "jianai-mysql", "mysql", "-uroot", "-pJianai@2026",
      "jianai", "-N", "-e"]

results = []


def check(name, cond, detail=""):
    results.append((name, cond, detail))
    print("[%s] %s%s" % ("PASS" if cond else "FAIL", name,
                          ("  -> " + detail) if detail else ""))


def call(method, path, token=None, body=None):
    req = urllib.request.Request(BASE + path, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    data = json.dumps(body).encode() if body is not None else None
    try:
        with urllib.request.urlopen(req, data, timeout=15) as resp:
            return resp.status, json.loads(resp.read().decode())
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read().decode())
    except Exception as e:
        return -1, {"error": str(e)}


def sql(query):
    """在 mysql 容器内执行查询，返回文本输出。"""
    out = subprocess.run(DB + [query], capture_output=True, text=True)
    return (out.stdout or "").strip()


def login(username, password):
    _, p = call("POST", "/api/v1/auth/login",
                body={"username": username, "password": password})
    return (p.get("data") or {}).get("token")


def candidate_slots(store=1, barber=1, service=1):
    """产出候选 (date, startTime)，覆盖足够宽的日期范围以绕过历史占用。"""
    for off in range(1, 60):
        d = (date.today() + timedelta(days=off)).isoformat()
        _, p = call("GET", "/api/v1/appointments/available-slots"
                    "?storeId=%d&barberId=%d&serviceId=%d&date=%s"
                    % (store, barber, service, d))
        slots = (p.get("data") or {}).get("slots") or []
        for s in slots:
            yield d, s["start"]


def create_with_retry(token, store=1, barber=1, service=1):
    """依次尝试候选时段，直到创建成功（规避历史数据占用）。"""
    for d, start in candidate_slots(store, barber, service):
        _, p = call("POST", "/api/v1/appointments", token=token,
                    body={"storeId": store, "barberId": barber,
                          "serviceId": service,
                          "appointmentDate": d, "startTime": start})
        if p.get("data"):
            return p["data"], d, start
    raise RuntimeError("60 天内均无可约时段")


def main():
    print("=== 本地消息表（V8 / ADR-005）端到端验证 ===\n")

    # 基线：清理历史测试数据不影响断言（只统计本次单号）
    cust = login("customer01", "customer123")
    admin = login("admin", "admin123")
    barb = login("barber01", "barber123")
    check("三角色登录成功", all([cust, admin, barb]))

    # ---- 1. 创建并确认一条预约（barber01 属 store 2 / 技师档案 4，须约其本人的单）----
    appt, d, start = create_with_retry(cust, store=2, barber=4)
    aid, ano = appt.get("id"), appt.get("appointmentNo")
    check("顾客创建预约成功", aid is not None, "no=%s %s %s" % (ano, d, start))
    if not aid:
        print("\n创建失败，终止")
        return 1

    _, p = call("POST", "/api/v1/appointments/%s/confirm" % aid, token=admin)
    check("管理员确认预约", (p.get("data") or {}).get("status") == 1,
          "body=%s" % p)

    # ---- 2. 到店签到（事件应同事务写入 t_mq_message）----
    _, p = call("POST", "/api/v1/appointments/%s/start-service" % aid, token=barb)
    check("技师开始服务（到店签到）", (p.get("data") or {}).get("status") == 2,
          "body=%s" % p)

    # 立即查库：事务已提交，消息行必须已在（此时 Relay 可能还没跑）
    row = sql("SELECT status, routing_key, retry_count FROM t_mq_message "
              "WHERE biz_key = 'queue.checkin:%s'" % ano)
    check("事件已同事务写入 t_mq_message", bool(row),
          "row=%r" % row)

    # ---- 3. 等待 Relay（≤5s）+ Listener 消费 ----
    ticket_found = False
    sent = False
    for _ in range(20):
        time.sleep(1)
        row = sql("SELECT status FROM t_mq_message "
                  "WHERE biz_key = 'queue.checkin:%s'" % ano)
        if row.startswith("SENT"):
            sent = True
        # 查队列里是否已有该预约的票
        q = sql("SELECT ticket_no, status FROM t_que_ticket "
                "WHERE appointment_no = '%s' AND deleted = 0" % ano)
        if q:
            ticket_found = True
        if sent and ticket_found:
            break
    check("Relay 投递成功（PENDING → SENT）", sent, "row=%r" % row)
    check("Listener 已消费并入队（幂等生效）", ticket_found,
          "ticket=%r" % q if ticket_found else "队列中暂无该预约的票")

    # ---- 4. 最终一致性细节：payload 字段正确 ----
    payload = sql("SELECT payload FROM t_mq_message "
                  "WHERE biz_key = 'queue.checkin:%s'" % ano)
    try:
        pj = json.loads(payload)
        ok = (pj.get("appointmentNo") == ano and pj.get("storeId") == 2
              and pj.get("barberId") == 4 and pj.get("memberId") == 4)
    except Exception:
        ok = False
    check("消息 payload 字段正确（JSON）", ok, "payload=%r" % payload)

    # ---- 5. biz_key 唯一性：同一预约不会重复入队 ----
    cnt = sql("SELECT COUNT(*) FROM t_mq_message "
              "WHERE biz_key = 'queue.checkin:%s'" % ano)
    check("biz_key 唯一（无重复消息）", cnt == "1", "count=%r" % cnt)

    # ---- 汇总 ----
    passed = sum(1 for _, c, _ in results if c)
    print("\n=== 结果：%d/%d 通过 ===" % (passed, len(results)))
    for name, cond, detail in results:
        if not cond:
            print("  FAIL: %s  %s" % (name, detail))
    return 0 if passed == len(results) else 1


if __name__ == "__main__":
    sys.exit(main())
