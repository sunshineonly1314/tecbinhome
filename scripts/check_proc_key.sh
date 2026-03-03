#!/bin/bash
JPID=$(ps aux | grep tecbinai-backend | grep -v grep | head -1 | awk '{print $2}')
echo "PID: $JPID"
cat /proc/$JPID/environ | tr '\0' '\n' | grep LICENSE_RSA | wc -c
cat /proc/$JPID/environ | tr '\0' '\n' | grep LICENSE_RSA | tail -c 60
