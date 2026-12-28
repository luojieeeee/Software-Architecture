#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Read-only checks for authentication, role permissions, and tenant scope."""

import json
import os
import urllib.error
import urllib.request


BASE_URL = os.environ.get("JIANAI_BASE_URL", "http://localhost:8080")
os.environ["NO_PROXY"] = "localhost,127.0.0.1"
urllib.request.install_opener(urllib.request.build_opener(urllib.request.ProxyHandler({})))
results = []


def call(method, path, token=None, body=None):
    headers = {"Accept": "application/json"}
    data = None
    if body is not None:
        headers["Content-Type"] = "application/json"
        data = json.dumps(body).encode("utf-8")
    if token:
        headers["Authorization"] = "Bearer " + token
    request = urllib.request.Request(BASE_URL + path, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(request, timeout=15) as response:
            return response.status, json.loads(response.read().decode("utf-8"))
    except urllib.error.HTTPError as error:
        try:
            return error.code, json.loads(error.read().decode("utf-8", "replace"))
        except Exception:
            return error.code, {}


def check(name, condition, actual):
    passed = bool(condition)
    results.append((name, passed))
    print(f"[{'PASS' if passed else 'FAIL'}] {name}: {actual}")


def login(username, password):
    _, response = call("POST", "/api/v1/auth/login", body={
        "username": username,
        "password": password,
    })
    token = (response.get("data") or {}).get("token")
    if response.get("code") != 200 or not token:
        raise RuntimeError("Login failed for " + username)
    return token


def main():
    customer = login("customer01", "customer123")
    manager = login("manager01", "manager123")
    admin = login("admin", "admin123")

    _, anonymous = call("GET", "/api/v1/members/me")
    check("anonymous member access is rejected", anonymous.get("code") == 401,
          f"business code {anonymous.get('code')}")

    _, malformed = call("GET", "/api/v1/members/me", "invalid.jwt.signature")
    check("malformed JWT is rejected", malformed.get("code") == 401,
          f"business code {malformed.get('code')}")

    _, current_user = call("GET", "/api/v1/auth/me", customer)
    own_member_id = (current_user.get("data") or {}).get("memberId")
    _, own_member = call("GET", f"/api/v1/members/{own_member_id}", customer)
    check("customer can read own member account", own_member.get("code") == 200,
          f"business code {own_member.get('code')}")

    _, member_page = call("GET", "/api/v1/members?current=1&size=100", admin)
    members = ((member_page.get("data") or {}).get("records") or [])
    other_member = next((item for item in members if item.get("id") != own_member_id), None)
    if other_member is None:
        raise RuntimeError("Security scope check requires a second existing member record")
    _, other_response = call("GET", f"/api/v1/members/{other_member['id']}", customer)
    check("customer cannot read another member account", other_response.get("code") == 403,
          f"business code {other_response.get('code')}")

    _, refund = call("POST", "/api/v1/payments/999999/refund", customer)
    check("customer cannot invoke staff refund", refund.get("code") == 403,
          f"business code {refund.get('code')}")

    _, callback = call("POST", "/api/v1/payments/callback?appointmentId=999999&success=true", customer)
    check("customer cannot invoke admin payment callback", callback.get("code") == 403,
          f"business code {callback.get('code')}")

    _, manager_queue = call("GET", "/api/v1/queue?storeId=2", manager)
    queue_rows = manager_queue.get("data") or []
    manager_scope_ok = manager_queue.get("code") == 200 and all(
        row.get("storeId") == 1 for row in queue_rows
    )
    check("manager queue query remains limited to the manager's store", manager_scope_ok,
          f"business code {manager_queue.get('code')}, visible stores="
          f"{sorted({row.get('storeId') for row in queue_rows})}")
    _, admin_queue = call("GET", "/api/v1/queue?storeId=2", admin)
    check("admin can query the other store's queue", admin_queue.get("code") == 200,
          f"business code {admin_queue.get('code')}")

    _, public_barber = call("GET", "/api/v1/barbers/4")
    check("public barber profile remains available without authentication",
          public_barber.get("code") == 200, f"business code {public_barber.get('code')}")

    _, invalid_appointment = call("POST", "/api/v1/appointments", customer, {
        "storeId": None,
        "barberId": None,
        "serviceId": None,
        "appointmentDate": None,
        "startTime": None,
    })
    check("invalid appointment payload is rejected before persistence",
          invalid_appointment.get("code") == 400,
          f"business code {invalid_appointment.get('code')}")

    passed = sum(1 for _, condition in results if condition)
    print(f"security checks passed: {passed}/{len(results)}")
    return 0 if passed == len(results) else 1


if __name__ == "__main__":
    raise SystemExit(main())
