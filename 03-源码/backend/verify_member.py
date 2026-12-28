#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""jianai-member 模块 端到端验证（FR-10/11/12 + R-3 并发正确性）。

直连 localhost:8080，覆盖：
  A. 会员建档（手机号脱敏 + 哈希去重）
  B. 储值充值（档位赠送服务端计算，不信任前端）
  C. 储值消费扣减（1 元 1 分赠积分 + 流水留痕）
  D. 退费（累计消费回退 + 防穿底）
  E. 积分扣减（防扣成负数）
  F. RBAC 第②③层：顾客看他人(403)、看自己(200)、顾客扣减(403)
  G. R-3 并发：N 并发扣同一余额，断言不透支且最终余额精确
  H. 冻结/解冻与冻结后拒绝资金操作
"""
import json
import time
import urllib.request
import urllib.error
from decimal import Decimal
from concurrent.futures import ThreadPoolExecutor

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


def money(s):
    return Decimal(str(s))


# ==================== A. 登录 + 建档 ====================
print("=== A. 登录与会员建档 ===")
admin = login("admin", "admin123")
manager = login("manager01", "manager123")
customer = login("customer01", "customer123")
check("三角色登录成功", all([admin, manager, customer]))

phone = "1380000%04d" % (int(time.time()) % 10000)
_, cr = call("POST", "/api/v1/members", token=admin,
             body={"phone": phone, "name": "验证会员"})
mid = (cr.get("data") or {}).get("id")
check("管理员建档成功", cr.get("code") == 200 and mid is not None, "memberId=%s" % mid)
check("手机号脱敏存储（不回显明文）",
      phone not in json.dumps(cr.get("data") or {}, ensure_ascii=False),
      "masked=%s" % (cr.get("data") or {}).get("phoneMasked"))

_, dup = call("POST", "/api/v1/members", token=admin, body={"phone": phone})
check("同手机号重复建档被拒（2003）", dup.get("code") == 2003, "code=%s" % dup.get("code"))

_, noPerm = call("POST", "/api/v1/members", token=customer,
                 body={"phone": "13900000001"})
check("顾客无建档权限（403）", noPerm.get("code") == 403, "code=%s" % noPerm.get("code"))

# ==================== B. 充值（档位赠送） ====================
print("\n=== B. 储值充值与档位赠送 ===")
_, rc = call("POST", "/api/v1/members/%s/recharge" % mid, token=admin,
             body={"amount": "1000.00", "bizNo": "RC-VERIFY-001"})
bal = money((rc.get("data") or {}).get("balance"))
check("充值 1000 到账 1080（档位赠 80，服务端计算）", bal == money("1080.00"),
      "balance=%s" % bal)

# 响应契约：枚举字段同时给出 code（落库值）与 label（中文展示）
_, logs = call("GET", "/api/v1/members/%s/balance-logs" % mid, token=admin)
log_list = logs.get("data") or []
types = [x.get("bizTypeLabel") for x in log_list]
check("充值产生 充值 + 充值赠送 两笔流水", "充值" in types and "充值赠送" in types,
      "types=%s" % types)

# 赠送不被前端左右：再充 500（应送 30）
_, rc2 = call("POST", "/api/v1/members/%s/recharge" % mid, token=admin,
              body={"amount": "500.00", "bizNo": "RC-VERIFY-002"})
bal = money((rc2.get("data") or {}).get("balance"))
check("再充 500 到账 1610（赠 30 档位生效）", bal == money("1610.00"), "balance=%s" % bal)

# ==================== C. 消费扣减 + 积分 ====================
print("\n=== C. 储值消费与积分 ===")
_, cs = call("POST", "/api/v1/members/%s/consume" % mid, token=admin,
             body={"amount": "300.00", "bizNo": "AP-VERIFY-001"})
csd = cs.get("data") or {}
bal = money(csd.get("balance"))
check("消费 300 后余额 1310", bal == money("1310.00"), "balance=%s" % bal)
check("消费赠积分 300（1 元 1 分）", csd.get("points") == 300, "points=%s" % csd.get("points"))

_, plogs = call("GET", "/api/v1/members/%s/point-logs" % mid, token=admin)
ptypes = [x.get("bizTypeLabel") for x in (plogs.get("data") or [])]
check("积分流水记录「消费赠送」", "消费赠送" in ptypes, "types=%s" % ptypes)

_, over = call("POST", "/api/v1/members/%s/consume" % mid, token=admin,
               body={"amount": "99999.00", "bizNo": "AP-VERIFY-OVER"})
check("余额不足拒绝扣减（2002，不透支）", over.get("code") == 2002, "code=%s" % over.get("code"))

# ==================== D. 退费 ====================
print("\n=== D. 退费 ===")
_, rf = call("POST", "/api/v1/members/%s/refund" % mid, token=admin,
             body={"amount": "300.00", "bizNo": "RF-VERIFY-001"})
bal = money((rf.get("data") or {}).get("balance"))
check("退费 300 后余额回到 1610", bal == money("1610.00"), "balance=%s" % bal)

_, rfOver = call("POST", "/api/v1/members/%s/refund" % mid, token=admin,
                 body={"amount": "99999.00", "bizNo": "RF-VERIFY-OVER"})
check("退费超出累计消费被拒（防穿底）", rfOver.get("code") != 200,
      "code=%s %s" % (rfOver.get("code"), rfOver.get("message")))

# ==================== E. 积分扣减 ====================
print("\n=== E. 积分 ===")
_, pd = call("POST", "/api/v1/members/%s/points/deduct" % mid, token=admin,
             body={"points": 100, "bizNo": "PT-VERIFY-001"})
check("积分扣减 100 后剩 200", (pd.get("data") or {}).get("points") == 200,
      "points=%s" % (pd.get("data") or {}).get("points"))

_, pdOver = call("POST", "/api/v1/members/%s/points/deduct" % mid, token=admin,
                 body={"points": 99999, "bizNo": "PT-VERIFY-OVER"})
check("积分不足拒绝扣减（防负数）", pdOver.get("code") != 200, "code=%s" % pdOver.get("code"))

# ==================== F. RBAC 数据级 ====================
print("\n=== F. RBAC 第②③层 ===")
_, me = call("GET", "/api/v1/members/me", token=customer)
check("顾客读自己的会员卡放行（memberId 派生）", me.get("code") == 200,
      "code=%s id=%s" % (me.get("code"), (me.get("data") or {}).get("id")))

_, other = call("GET", "/api/v1/members/%s" % mid, token=customer)
check("顾客读他人会员被拦截（403）", other.get("code") == 403,
      "code=%s %s" % (other.get("code"), other.get("message")))

_, csNoPerm = call("POST", "/api/v1/members/%s/consume" % mid, token=customer,
                   body={"amount": "10.00", "bizNo": "AP-NO-PERM"})
check("顾客执行扣减被拦截（403，仅管理员/店长）", csNoPerm.get("code") == 403,
      "code=%s" % csNoPerm.get("code"))

_, mgrOk = call("GET", "/api/v1/members/%s" % mid, token=manager)
check("店长读会员放行", mgrOk.get("code") == 200, "code=%s" % mgrOk.get("code"))

# ==================== G. R-3 并发扣减（不透支 + 余额精确） ====================
print("\n=== G. R-3 并发扣减正确性 ===")
_, rc3 = call("POST", "/api/v1/members/%s/recharge" % mid, token=admin,
              body={"amount": "100.00", "bizNo": "RC-VERIFY-003"})
before = money((rc3.get("data") or {}).get("balance"))
CONCURRENCY = 10
PER = Decimal("50.00")   # 10 × 50 = 500，余额足够约 1710 → 应全部成功


def do_consume(i):
    _, r = call("POST", "/api/v1/members/%s/consume" % mid, token=admin,
                body={"amount": str(PER), "bizNo": "AP-CONC-%03d" % i})
    return r.get("code")


with ThreadPoolExecutor(max_workers=CONCURRENCY) as ex:
    codes = list(ex.map(do_consume, range(CONCURRENCY)))
ok_cnt = sum(1 for c in codes if c == 200)
_, after_r = call("GET", "/api/v1/members/%s" % mid, token=admin)
after = money((after_r.get("data") or {}).get("balance"))
expected = before - PER * ok_cnt
check("并发扣减余额精确（无丢失更新）", after == expected,
      "%s - %d×%s = %s，实际 %s" % (before, ok_cnt, PER, expected, after))
check("并发扣减未透支（余额 ≥ 0）", after >= 0, "after=%s" % after)
check("并发扣减无重复成功（10 次各扣一次）", ok_cnt == CONCURRENCY,
      "成功=%d codes=%s" % (ok_cnt, codes))

# ==================== H. 冻结 ====================
print("\n=== H. 冻结与解冻 ===")
_, fz = call("POST", "/api/v1/members/%s/freeze" % mid, token=admin)
check("冻结成功（status=0 / 已冻结）",
      (fz.get("data") or {}).get("statusLabel") == "已冻结",
      "status=%s label=%s" % ((fz.get("data") or {}).get("status"),
                              (fz.get("data") or {}).get("statusLabel")))

_, fzCs = call("POST", "/api/v1/members/%s/consume" % mid, token=admin,
               body={"amount": "10.00", "bizNo": "AP-FROZEN"})
check("冻结会员拒绝资金操作（2004 已冻结）", fzCs.get("code") == 2004,
      "code=%s %s" % (fzCs.get("code"), fzCs.get("message")))

_, uf = call("POST", "/api/v1/members/%s/unfreeze" % mid, token=admin)
check("解冻成功（status=1 / 正常）",
      (uf.get("data") or {}).get("statusLabel") == "正常",
      "status=%s label=%s" % ((uf.get("data") or {}).get("status"),
                              (uf.get("data") or {}).get("statusLabel")))

_, ufCs = call("POST", "/api/v1/members/%s/consume" % mid, token=admin,
               body={"amount": "10.00", "bizNo": "AP-AFTER-UNFREEZE"})
check("解冻后资金操作恢复", ufCs.get("code") == 200, "code=%s" % ufCs.get("code"))

# ==================== 汇总 ====================
print("\n================ 汇总 ================")
passed = sum(1 for _, c, _ in results if c)
total = len(results)
print("通过 %d / %d" % (passed, total))
for name, c, detail in results:
    if not c:
        print("  [FAIL] %s -> %s" % (name, detail))
raise SystemExit(0 if passed == total else 1)
