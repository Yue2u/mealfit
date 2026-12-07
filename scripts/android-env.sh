#!/usr/bin/env bash
# Locate the Android SDK and adb on Linux (or WSL) and export them.
#
# Source it from another script or from your shell:
#   source scripts/android-env.sh
#
# Resolution order: ANDROID_HOME -> ANDROID_SDK_ROOT -> sdk.dir in
# local.properties -> $HOME/android-sdk.

if [[ -n "${BASH_SOURCE[0]:-}" ]]; then
    _mealfit_script_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
else
    _mealfit_script_dir="$(pwd)/scripts"
fi
_mealfit_root="$(cd "$_mealfit_script_dir/.." && pwd)"

if [[ -z "${ANDROID_HOME:-}" ]]; then
    if [[ -z "${ANDROID_SDK_ROOT:-}" && -f "$_mealfit_root/local.properties" ]]; then
        ANDROID_SDK_ROOT="$(sed -n 's/^[[:space:]]*sdk\.dir[[:space:]]*=[[:space:]]*//p' \
            "$_mealfit_root/local.properties" | tail -n 1)"
    fi
    ANDROID_HOME="${ANDROID_SDK_ROOT:-$HOME/android-sdk}"
fi

ANDROID_HOME="${ANDROID_HOME/#\~/$HOME}"
export ANDROID_HOME
export ANDROID_SDK_ROOT="$ANDROID_HOME"

case ":$PATH:" in
    *":$ANDROID_HOME/platform-tools:"*) ;;
    *) export PATH="$PATH:$ANDROID_HOME/platform-tools" ;;
esac

export MEALFIT_ROOT="$_mealfit_root"
unset _mealfit_script_dir _mealfit_root
