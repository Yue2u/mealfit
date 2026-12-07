#!/usr/bin/env bash
# Build the debug APK for the Android device connected over USB, install it
# and launch it. Linux and WSL friendly.
#
#   scripts/usb-build.sh                 # build, install, launch
#   scripts/usb-build.sh --no-launch     # build and install only
#   scripts/usb-build.sh --logs          # build, install, launch, then logcat
#   scripts/usb-build.sh --device R58M   # pick one of several devices
#   scripts/usb-build.sh --abi arm64-v8a # skip ABI detection
#   scripts/usb-build.sh --fresh         # uninstall the old app first
#   scripts/usb-build.sh --no-build      # install an already built APK
#   scripts/usb-build.sh --apk path.apk  # install a specific APK
#
# Requires: JDK 17, ./gradlew, Android SDK platform-tools, USB debugging on.

set -euo pipefail

script_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=scripts/android-env.sh
source "$script_dir/android-env.sh"
root="$MEALFIT_ROOT"

device=""
abi=""
launch=1
logs=0
fresh=0
build=1
apk=""

usage() {
    awk 'NR > 1 && /^#/ { sub(/^# ?/, ""); print; next } NR > 1 { exit }' "${BASH_SOURCE[0]}"
}

while (($#)); do
    case "$1" in
        --device|-d) device="${2:?--device needs a serial}"; shift 2 ;;
        --abi) abi="${2:?--abi needs a value}"; shift 2 ;;
        --apk) apk="${2:?--apk needs a path}"; shift 2 ;;
        --no-launch) launch=0; shift ;;
        --logs) logs=1; shift ;;
        --fresh) fresh=1; shift ;;
        --no-build) build=0; shift ;;
        -h|--help) usage; exit 0 ;;
        *) echo "Unknown option: $1" >&2; usage >&2; exit 2 ;;
    esac
done

die() { echo "error: $*" >&2; exit 1; }

# --- prerequisites -----------------------------------------------------------

command -v java >/dev/null 2>&1 || die "Java not found. Install JDK 17 (e.g. sudo apt install openjdk-17-jdk)."
java_major="$(java -version 2>&1 | sed -n 's/.*version "\([0-9]*\).*/\1/p' | head -n1)"
if [[ -n "$java_major" && "$java_major" -lt 17 ]]; then
    die "JDK 17+ is required, found Java $java_major."
fi

[[ -d "$ANDROID_HOME" ]] || die "Android SDK not found at '$ANDROID_HOME'. Set ANDROID_HOME or sdk.dir in local.properties."
[[ -x "$ANDROID_HOME/platform-tools/adb" ]] || die "adb not found in $ANDROID_HOME/platform-tools. Install platform-tools via sdkmanager."
adb="$ANDROID_HOME/platform-tools/adb"

if [[ $logs -eq 1 && $launch -eq 0 ]]; then
    die "--logs needs --launch."
fi

# --- pick the device ---------------------------------------------------------

if [[ -z "$device" ]]; then
    mapfile -t attached < <("$adb" devices | awk 'NR > 1 && NF >= 2 && $2 == "device" { print $1 }')
    mapfile -t unauthorized < <("$adb" devices | awk 'NR > 1 && $2 == "unauthorized" { print $1 }')

    if ((${#attached[@]} == 0)); then
        if ((${#unauthorized[@]} > 0)); then
            die "Device ${unauthorized[*]} is unauthorized. Unlock it and accept the 'Allow USB debugging' prompt."
        fi
        cat >&2 <<'EOF'
No USB device found.

Checklist:
  1. Enable Developer options and USB debugging on the phone.
  2. Connect the cable and pick "File transfer" / "USB debugging" mode.
  3. Accept the RSA fingerprint prompt on the phone.
  4. Run: adb devices
EOF
        exit 1
    fi

    if ((${#attached[@]} > 1)); then
        echo "Several devices are attached:" >&2
        printf '  %s\n' "${attached[@]}" >&2
        die "Pick one with --device <serial>."
    fi
    device="${attached[0]}"
fi

state="$("$adb" -s "$device" get-state 2>/dev/null || true)"
[[ "$state" == "device" ]] || die "Device '$device' is not ready (state: ${state:-missing}). Run: adb devices"

model="$("$adb" -s "$device" shell getprop ro.product.model 2>/dev/null | tr -d '\r')"
android_version="$("$adb" -s "$device" shell getprop ro.build.version.release 2>/dev/null | tr -d '\r')"
echo "Device : ${model:-unknown} (${android_version:-?}), serial $device"

# --- choose the APK ----------------------------------------------------------

if [[ -z "$apk" ]]; then
    if [[ -z "$abi" ]]; then
        abi="$("$adb" -s "$device" shell getprop ro.product.cpu.abi 2>/dev/null | tr -d '\r')"
        case "$abi" in
            arm64-v8a|aarch64) abi="arm64-v8a" ;;
            x86_64|x86_64-v2|x86_64-v3) abi="x86_64" ;;
            *) abi="universal" ;;
        esac
    fi
    echo "ABI    : $abi"

    if [[ $build -eq 1 ]]; then
        echo "Building :app:assembleDebug ..."
        (cd "$root" && bash ./gradlew :app:assembleDebug --console=plain)
    fi
    apk="$root/app/build/outputs/apk/debug/app-$abi-debug.apk"
fi

[[ -f "$apk" ]] || die "APK not found: $apk. Run without --no-build first."

# --- install and launch ------------------------------------------------------

package="com.mealfit.debug"
activity="$package/com.mealfit.MainActivity"

if [[ $fresh -eq 1 ]]; then
    echo "Uninstalling $package ..."
    "$adb" -s "$device" uninstall "$package" >/dev/null 2>&1 || true
fi

echo "Installing $(basename "$apk") ($(du -h "$apk" | cut -f1)) ..."
"$adb" -s "$device" install -r "$apk"

if [[ $launch -eq 1 ]]; then
    echo "Launching $activity ..."
    "$adb" -s "$device" shell am force-stop "$package" >/dev/null 2>&1 || true
    "$adb" -s "$device" shell am start -n "$activity"
fi

if [[ $logs -eq 1 ]]; then
    echo "Streaming logcat for MealFit (Ctrl+C to stop) ..."
    pid="$("$adb" -s "$device" shell pidof -s "$package" 2>/dev/null | tr -d '\r')"
    if [[ -n "$pid" ]]; then
        exec "$adb" -s "$device" logcat -v time --pid="$pid"
    else
        exec "$adb" -s "$device" logcat -v time | grep --line-buffered -iE "mealfit|AndroidRuntime"
    fi
fi

echo "Done."
