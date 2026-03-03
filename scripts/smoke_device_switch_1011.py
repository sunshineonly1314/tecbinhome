#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
生产环境冒烟：验证 1010 -> /devices/switch -> 旧设备再验触发 1011（冷却）

注意：会真实修改该 key 的绑定设备状态，仅用于测试专用 key。
"""
import requests

BASE = "https://www.tecbinai.com/api/api"
VERIFY_URL = f"{BASE}/v1/license/verify"
SWITCH_URL = f"{BASE}/v1/license/devices/switch"

KEY = "test-switch-fresh"  # 仅使用测试专用 key

NEW_DEVICE_ID = "a1b2c3d4e5f6789012345678abcdef12"  # 32位hex（客户端新版约定）

COMMON = {
    "key": KEY,
    "deviceName": "SmokeTest",
    "osInfo": "Windows 10.0.26200 (x64)",
    "appVersion": "2026.2.0",
    "shownNotificationIds": [],
}

def post(url: str, payload: dict):
    r = requests.post(url, json=payload, timeout=20)
    r.raise_for_status()
    return r.json()

def main():
    # 1) 新设备验证，预期 1010（需要确认切换）
    req_new = {
        **COMMON,
        "deviceId": NEW_DEVICE_ID.upper(),               # 故意大写，验证服务端归一化
        "deviceFingerprint": f"  {NEW_DEVICE_ID}  ",     # 故意带空格
    }
    v1 = post(VERIFY_URL, req_new)
    data1 = v1.get("data", {})
    print("verify(new) valid=", data1.get("valid"), "errorCode=", data1.get("errorCode"))
    existing_device_id = (data1.get("device") or {}).get("existingDeviceId")
    print("existingDeviceId=", existing_device_id)
    if data1.get("errorCode") != 1010 or not existing_device_id:
        print("SKIP: 未拿到 1010/existingDeviceId（可能 key 状态不符合预期）")
        return

    # 2) 确认切换
    sw = post(SWITCH_URL, req_new)
    data_sw = sw.get("data", {})
    print("switch valid=", data_sw.get("valid"), "errorCode=", data_sw.get("errorCode"))
    if not data_sw.get("valid"):
        print("FAIL: switch 未成功")
        return

    # 3) 旧设备再次验证，预期 1011（冷却中）
    req_old = {
        **COMMON,
        "deviceId": existing_device_id,
        # 旧设备不传 fingerprint（兼容历史客户端/历史 deviceId 形态）
    }
    v2 = post(VERIFY_URL, req_old)
    data2 = v2.get("data", {})
    print("verify(old) valid=", data2.get("valid"), "errorCode=", data2.get("errorCode"))
    cooldown = (data2.get("device") or {}).get("cooldownRemainingHours")
    print("cooldownRemainingHours=", cooldown)

if __name__ == "__main__":
    main()

