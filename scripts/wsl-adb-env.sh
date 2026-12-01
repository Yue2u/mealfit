#!/usr/bin/env bash
# Source this file in a WSL shell:  source scripts/wsl-adb-env.sh
#
# Why: WSL2 cannot route to the phone's LAN (the Windows host reaches it through
# a VPN/TUN interface), so we reuse the adb *server* running on Windows instead
# of talking to the phone directly.

ANDROID_HOME="${ANDROID_HOME:-$HOME/android-sdk}"
export ANDROID_HOME
export PATH="$PATH:$ANDROID_HOME/platform-tools"

WIN_HOST="$(ip route show default | awk '{print $3}')"
export ADB_SERVER_SOCKET="tcp:${WIN_HOST}:5037"

echo "ANDROID_HOME=$ANDROID_HOME"
echo "ADB_SERVER_SOCKET=$ADB_SERVER_SOCKET"
echo "Start the Windows daemon if not running:"
echo "  powershell.exe -NoProfile -Command \"& 'C:\\Users\\<you>\\AppData\\Local\\Android\\Sdk\\platform-tools\\adb.exe' -a server nodaemon\""
