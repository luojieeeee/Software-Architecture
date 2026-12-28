#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Verify simultaneous booking requests against the running demo backend.

The script picks one currently available slot, sends ten requests for that same
slot at once, and removes only rows carrying its unique marker in a finally block.
"""

import concurrent.futures
import hashlib
import json
import os
import secrets
import subprocess
import threading
import urllib.error
import urllib.parse
import urllib.request
from datetime import date, timedelta
from uuid import uuid4


BASE_URL = os.environ.get("JIANAI_BASE_URL", "http://localhost:8080")
STORE_ID = 1
BARBER_ID = 1
SERVICE_ID = 1
CUSTOMER_COUNT = 10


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
        with urllib.request.urlopen(request, timeout=20) as response:
            return response.status, json.loads(response.read().decode("utf-8"))
    except urllib.error.HTTPError as error:
        payload = json.loads(error.read().decode("utf-8", "replace"))
        return error.code, payload


def login(username, password):
    _, response = call("POST", "/api/v1/auth/login", body={
        "username": username,
        "password": password,
    })
    token = (response.get("data") or {}).get("token")
    if response.get("code") != 200 or not token:
        raise RuntimeError("Customer login failed")
    return token


def create_customers(admin_token, username_prefix, phones):
    customers = []
    for index in range(CUSTOMER_COUNT):
        username = f"{username_prefix}_{index}"
        phone = "138" + str(secrets.randbelow(100_000_000)).zfill(8)
        phones.append(phone)
        _, delivery = call("POST", "/api/v1/auth/phone-code", body={
            "purpose": "REGISTER",
            "phone": phone,
        })
        challenge_id = (delivery.get("data") or {}).get("challengeId")
        if delivery.get("code") != 200 or not challenge_id:
            raise RuntimeError("Could not request a registration code for a temporary customer")
        _, inbox = call("GET", "/api/v1/auth/demo-inbox/" + challenge_id, token=admin_token)
        code = (inbox.get("data") or {}).get("code")
        if inbox.get("code") != 200 or not code:
            raise RuntimeError("Could not read a registration code from the demo inbox")
        password = "Race" + secrets.token_urlsafe(9) + "7!"
        _, registration = call("POST", "/api/v1/auth/register-verified", body={
            "registration": {
                "username": username,
                "phone": phone,
                "password": password,
                "confirmPassword": password,
            },
            "proof": {
                "phone": phone,
                "challengeId": challenge_id,
                "code": code,
            },
        })
        token = (registration.get("data") or {}).get("token")
        if registration.get("code") != 200 or not token:
            raise RuntimeError("Could not create a temporary customer account")
        customers.append(token)
    return customers


def find_available_slot():
    for offset in range(1, 180):
        appointment_date = (date.today() + timedelta(days=offset)).isoformat()
        query = urllib.parse.urlencode({
            "storeId": STORE_ID,
            "barberId": BARBER_ID,
            "serviceId": SERVICE_ID,
            "date": appointment_date,
        })
        _, response = call("GET", "/api/v1/appointments/available-slots?" + query)
        slots = (response.get("data") or {}).get("slots") or []
        if response.get("code") == 200 and slots:
            return appointment_date, slots[0]["start"]
    raise RuntimeError("Could not find an available demo slot")


def create_appointment(token, appointment_date, start_time, marker, gate):
    gate.wait(timeout=15)
    try:
        return call("POST", "/api/v1/appointments", token=token, body={
            "storeId": STORE_ID,
            "barberId": BARBER_ID,
            "serviceId": SERVICE_ID,
            "appointmentDate": appointment_date,
            "startTime": start_time,
            "remark": marker,
        })
    except Exception as error:
        return -1, {"code": -1, "message": str(error)}


def database_settings():
    env_path = os.path.join(os.path.dirname(__file__), "..", "deploy", ".env")
    settings = {}
    if os.path.isfile(env_path):
        with open(env_path, encoding="utf-8") as env_file:
            for line in env_file:
                line = line.strip()
                if not line or line.startswith("#") or "=" not in line:
                    continue
                name, value = line.split("=", 1)
                settings[name.strip()] = value.strip().strip("\"'")
    return settings.get("MYSQL_USER", "jianai"), settings.get("MYSQL_PASSWORD", "Jianai@2026")


def cleanup(marker, username_prefix, phones):
    username, password = database_settings()
    phone_hashes = ",".join(
        "'" + hashlib.sha256(phone.encode("utf-8")).hexdigest() + "'" for phone in phones
    ) or "'__no_test_phone_hash__'"
    sql = (
        "DELETE payment FROM t_apt_payment_order payment "
        "JOIN t_ap_appointment appointment ON appointment.id=payment.appointment_id "
        f"WHERE appointment.remark='{marker}'; "
        f"DELETE FROM t_ap_appointment WHERE remark='{marker}'; "
        "DELETE FROM t_sys_user_role WHERE user_id IN "
        f"(SELECT id FROM t_sys_user WHERE username LIKE '{username_prefix}%'); "
        "DELETE FROM t_mbr_balance_log WHERE member_id IN "
        f"(SELECT member_id FROM t_sys_user WHERE username LIKE '{username_prefix}%'); "
        "DELETE FROM t_mbr_point_log WHERE member_id IN "
        f"(SELECT member_id FROM t_sys_user WHERE username LIKE '{username_prefix}%'); "
        "DELETE FROM t_mbr_card WHERE member_id IN "
        f"(SELECT member_id FROM t_sys_user WHERE username LIKE '{username_prefix}%'); "
        "DELETE FROM t_mbr_account WHERE member_id IN "
        f"(SELECT member_id FROM t_sys_user WHERE username LIKE '{username_prefix}%'); "
        "DELETE member FROM t_mbr_member member JOIN t_sys_user user ON user.member_id=member.id "
        f"WHERE user.username LIKE '{username_prefix}%'; "
        f"DELETE FROM t_sys_user WHERE username LIKE '{username_prefix}%'; "
        + "DELETE FROM t_ops_phone_code WHERE phone_hash IN (" + phone_hashes + "); "
        f"SELECT COUNT(*) FROM t_ap_appointment WHERE remark='{marker}'; "
        "SELECT COUNT(*) FROM t_sys_user "
        f"WHERE username LIKE '{username_prefix}%'; "
        "SELECT COUNT(*) FROM t_mbr_member WHERE phone_hash IN ("
        + phone_hashes + "); "
        "SELECT COUNT(*) FROM t_ops_phone_code WHERE phone_hash IN ("
        + phone_hashes + ");"
    )
    result = subprocess.run([
        "docker", "exec", "-e", "MYSQL_PWD=" + password,
        "jianai-mysql", "mysql", "--user", username, "--database", "jianai",
        "--batch", "--skip-column-names", "-e", sql,
    ], capture_output=True, text=True, encoding="utf-8")
    if result.returncode != 0:
        raise RuntimeError("Temporary appointment cleanup failed: " + result.stderr.strip())
    leftovers = result.stdout.strip().splitlines()[-4:]
    if leftovers != ["0", "0", "0", "0"]:
        raise RuntimeError("Temporary accounts, appointments, or verification codes remain after cleanup")


def main():
    marker = "CONCURRENCY-" + uuid4().hex[:20]
    username_prefix = "race_" + secrets.token_hex(5)
    phones = []
    try:
        admin_token = login("admin", "admin123")
        appointment_date, start_time = find_available_slot()
        customers = create_customers(admin_token, username_prefix, phones)
        gate = threading.Barrier(CUSTOMER_COUNT)
        with concurrent.futures.ThreadPoolExecutor(max_workers=CUSTOMER_COUNT) as executor:
            pending = [executor.submit(
                create_appointment, token, appointment_date, start_time, marker, gate
            ) for token in customers]
            responses = [future.result() for future in pending]

        accepted = [payload for _, payload in responses if payload.get("code") == 200]
        rejected = [payload for _, payload in responses if payload.get("code") != 200]
        slot_conflicts = [payload for payload in rejected if payload.get("code") == 1001]
        server_errors = [status for status, _ in responses if status >= 500 or status < 0]
        print(f"slot={appointment_date} {start_time}, distinct customers={CUSTOMER_COUNT}")
        print(f"created={len(accepted)}, slot conflicts={len(slot_conflicts)}, "
              f"transport/server errors={len(server_errors)}")
        print("business codes=" + ",".join(str(payload.get("code")) for payload in rejected))
        if len(accepted) != 1 or len(slot_conflicts) != CUSTOMER_COUNT - 1 or server_errors:
            raise RuntimeError("Concurrent booking did not produce exactly one successful reservation")
    finally:
        cleanup(marker, username_prefix, phones)
        print("temporary customers, appointments, payment orders, and verification codes cleaned")


if __name__ == "__main__":
    main()
