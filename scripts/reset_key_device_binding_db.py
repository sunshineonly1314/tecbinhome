#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Reset a license key to "initial" device state (direct DB).

What it does:
  - Deletes ALL rows in `key_devices` for the given key_id (removes active + history)
  - Clears `verification_keys.last_verify_at` (optional but aligns with "initial")

What it does NOT do:
  - Does not change status/expires_at/device_limit/use_count/max_use_count

DB credentials are extracted from `scripts/check_bound_keys.py` to avoid
duplicating secrets.

Usage:
  python scripts/reset_key_device_binding_db.py clawd-xxxxxxxx-xxxxxxxx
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
        print("Usage: python scripts/reset_key_device_binding_db.py <licenseKey>")
        return 2

    key_value = argv[1].strip()
    cfg = _extract_mysql_cfg_from_script(SOURCE_CFG)

    conn = mysql.connector.connect(**cfg)
    try:
        conn.start_transaction()
        cur = conn.cursor(dictionary=True)

        cur.execute(
            "SELECT id FROM verification_keys WHERE key_value = %s",
            (key_value,),
        )
        row = cur.fetchone()
        if not row:
            conn.rollback()
            print("notFound=true")
            return 0

        key_id = row["id"]

        # Delete device bindings (active + history)
        cur.execute("DELETE FROM key_devices WHERE key_id = %s", (key_id,))
        deleted = cur.rowcount

        # Clear last_verify_at to look like initial state
        cur.execute("UPDATE verification_keys SET last_verify_at = NULL WHERE id = %s", (key_id,))

        conn.commit()
        print(f"deletedKeyDevices={deleted}")
        print("clearedLastVerifyAt=true")
        return 0
    except Exception:
        try:
            conn.rollback()
        except Exception:
            pass
        raise
    finally:
        try:
            conn.close()
        except Exception:
            pass


if __name__ == "__main__":
    raise SystemExit(main(sys.argv))

