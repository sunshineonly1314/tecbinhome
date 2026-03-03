#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Query bound device count for a license key (direct DB).

To avoid embedding DB credentials in this script, it extracts the MySQL
connection parameters from the existing script `scripts/check_bound_keys.py`.

Usage:
  python scripts/query_key_devices_db.py clawd-xxxxxxxxxxxxxxxxx-xxxxxxxx
"""

from __future__ import annotations

import re
import sys
from pathlib import Path

import mysql.connector


ROOT = Path(__file__).resolve().parents[1]
SOURCE_CFG = ROOT / "scripts" / "check_bound_keys.py"


def _extract_mysql_cfg_from_script(path: Path) -> dict:
    text = path.read_text(encoding="utf-8", errors="ignore")

    def pick(name: str, default=None):
        m = re.search(rf"{name}\s*=\s*'([^']+)'", text)
        return m.group(1) if m else default

    host = pick("host")
    user = pick("user")
    password = pick("password")
    database = pick("database")

    m_port = re.search(r"port\s*=\s*(\d+)", text)
    port = int(m_port.group(1)) if m_port else 3306

    missing = [k for k, v in {"host": host, "user": user, "password": password, "database": database}.items() if not v]
    if missing:
        raise RuntimeError(f"Cannot extract MySQL config from {path} (missing: {', '.join(missing)})")

    return {"host": host, "port": port, "user": user, "password": password, "database": database}


def main(argv: list[str]) -> int:
    if len(argv) != 2:
        print("Usage: python scripts/query_key_devices_db.py <licenseKey>")
        return 2

    key_value = argv[1].strip()
    cfg = _extract_mysql_cfg_from_script(SOURCE_CFG)

    # Avoid hanging forever if network/MySQL is flaky.
    # `connection_timeout` is in seconds.
    conn = mysql.connector.connect(**cfg, connection_timeout=10)
    try:
        cur = conn.cursor(dictionary=True)

        # Fetch key + device_limit
        cur.execute(
            """
            SELECT id, key_value, status, expires_at, device_limit
            FROM verification_keys
            WHERE key_value = %s
            """,
            (key_value,),
        )
        key = cur.fetchone()
        if not key:
            print("notFound=true")
            return 0

        # Count active bound devices
        cur.execute(
            """
            SELECT COUNT(*) AS bound_active
            FROM key_devices d
            WHERE d.key_id = %s AND d.is_active = 1
            """,
            (key["id"],),
        )
        bound_active = (cur.fetchone() or {}).get("bound_active", 0)

        print(f"key={key_value}")
        print(f"status={key.get('status')}")
        print(f"expiresAt={key.get('expires_at')}")
        print(f"deviceLimit={key.get('device_limit')}")
        print(f"boundActive={bound_active}")
        return 0
    finally:
        try:
            conn.close()
        except Exception:
            pass


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))

