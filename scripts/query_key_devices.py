#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Query bound device count for a license key (production).

This script calls:
  POST https://www.tecbinai.com/api/api/v1/license/devices

It computes the required HMAC sign by extracting SIGN_SECRET_KEY from
backend source code, so the secret is not embedded in CLI arguments.

Usage:
  python scripts/query_key_devices.py clawd-xxxxxxxxxxxxxxxxx-xxxxxxxx
"""

from __future__ import annotations

import hashlib
import hmac
import json
import re
import sys
import time
import uuid
from pathlib import Path
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen


API_URL = "https://www.tecbinai.com/api/api/v1/license/devices"

LICENSE_SERVICE_PATH = (
    Path(__file__).resolve().parents[1]
    / "backend"
    / "src"
    / "main"
    / "java"
    / "com"
    / "tecbinai"
    / "service"
    / "LicenseService.java"
)


def _extract_sign_secret(path: Path) -> str:
    text = path.read_text(encoding="utf-8", errors="ignore")
    m = re.search(r'SIGN_SECRET_KEY\s*=\s*"([^"]+)"', text)
    if not m:
        raise RuntimeError(f"Cannot find SIGN_SECRET_KEY in {path}")
    return m.group(1)


def _hmac_sign(secret: str, key: str, device_id: str, timestamp_ms: int, nonce: str) -> str:
    data = f"{key}|{device_id}|{timestamp_ms}|{nonce}"
    return hmac.new(secret.encode("utf-8"), data.encode("utf-8"), hashlib.sha256).hexdigest()


def main(argv: list[str]) -> int:
    if len(argv) != 2:
        print("Usage: python scripts/query_key_devices.py <licenseKey>")
        return 2

    key = argv[1].strip()
    secret = _extract_sign_secret(LICENSE_SERVICE_PATH)

    device_id = "query-" + uuid.uuid4().hex[:8]
    ts = int(time.time() * 1000)
    nonce = uuid.uuid4().hex[:16]
    sign = _hmac_sign(secret, key, device_id, ts, nonce)

    payload = json.dumps(
        {"key": key, "deviceId": device_id, "timestamp": ts, "nonce": nonce, "sign": sign},
        ensure_ascii=False,
    ).encode("utf-8")

    req = Request(API_URL, data=payload, headers={"Content-Type": "application/json"})

    try:
        with urlopen(req, timeout=15) as resp:
            body = resp.read().decode("utf-8", errors="replace")
    except HTTPError as e:
        err_body = ""
        try:
            err_body = e.read().decode("utf-8", errors="replace")
        except Exception:
            pass
        print(f"HTTPError: {e.code} {e.reason}")
        if err_body:
            print(err_body)
        return 1
    except URLError as e:
        print(f"URLError: {e}")
        return 1

    obj = json.loads(body)
    data = obj.get("data") or {}
    print(f"boundCount={data.get('boundCount')}")
    print(f"deviceLimit={data.get('deviceLimit')}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))

