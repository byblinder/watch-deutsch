#!/bin/sh
# Re-enables the system apps disabled on the Galaxy Watch on 2026-11-24.
# Usage: ./scripts/restore-system-apps.sh [package ...]   (no args = all)
# Needs the watch connected over adb (Wireless debugging on).

PACKAGES="${*:-com.samsung.android.wear.shealth
com.samsung.android.bixby.agent
com.samsung.android.bixby.wakeup
com.google.android.wearable.assistant
com.samsung.android.dqagent
com.sec.android.diagmonagent
com.google.android.apps.maps
com.google.android.apps.messaging
com.samsung.android.app.reminder
com.samsung.android.watch.compass
com.samsung.android.watch.cameracontroller
com.samsung.android.wear.musictransfer}"

for p in $PACKAGES; do
  printf '%s: ' "$p"
  adb shell pm enable "$p" 2>/dev/null || adb shell cmd package install-existing "$p"
done
