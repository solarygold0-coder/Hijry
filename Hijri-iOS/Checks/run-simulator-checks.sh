#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")/.."

build_dir="${1:-$PWD/build/simulator}"
xcodebuild -project Hijri.xcodeproj -scheme Hijri -configuration Release \
    -destination 'generic/platform=iOS Simulator' -derivedDataPath "$build_dir" \
    CODE_SIGNING_ALLOWED=NO build

app="$build_dir/Build/Products/Release-iphonesimulator/Hijri.app"
bundle_id="$(/usr/libexec/PlistBuddy -c 'Print :CFBundleIdentifier' "$app/Info.plist")"
if [[ "${HIJRI_ADHOC_SIMULATOR_SIGNING:-0}" == 1 ]]; then
    /usr/bin/codesign --force --sign - "$app/PlugIns/HijriWidget.appex"
    /usr/bin/codesign --force --sign - "$app"
    /usr/bin/codesign --verify --deep --strict "$app"
fi
active_simulator=""
fresh_simulator=""
cleanup() {
    if [[ -n "$active_simulator" ]]; then
        python3 -c 'import subprocess, sys; subprocess.run(["xcrun", "simctl", "shutdown", sys.argv[1]], timeout=15)' "$active_simulator" >/dev/null 2>&1 || true
    fi
    if [[ -n "$fresh_simulator" ]]; then
        python3 -c 'import subprocess, sys; subprocess.run(["xcrun", "simctl", "delete", sys.argv[1]], timeout=15)' "$fresh_simulator" >/dev/null 2>&1 || true
    fi
}
trap cleanup EXIT

sdk="$(xcrun --sdk iphonesimulator --show-sdk-version)"
if [[ -n "${HIJRI_SIMULATOR_MODEL:-}" ]]; then
    set -- "$HIJRI_SIMULATOR_MODEL"
else
    set -- 'iPhone 18 Pro Max' 'iPad Pro 13-inch (M5)'
fi
for model in "$@"; do
    printf 'Looking up simulator for %s\n' "$model"
    selection="$(python3 -c 'import subprocess; subprocess.run(["xcrun", "simctl", "list", "-j"], check=True, timeout=45)' |
        python3 Checks/simulator-destination.py "$model" "$sdk")"
    IFS=' ' read -r simulator runtime state device_type <<<"$selection"
    printf 'Checking %s using %s\n' "$model" "$runtime"
    if [[ "$simulator" == uncreated || "${HIJRI_FRESH_SIMULATORS:-0}" == 1 ]]; then
        printf 'Creating simulator for %s\n' "$model"
        fresh_simulator="$(python3 -c 'import subprocess, sys; subprocess.run(["xcrun", "simctl", "create", *sys.argv[1:]], check=True, timeout=75)' \
            "Hijri check - $model" "$device_type" "$runtime")"
        simulator="$fresh_simulator"
        state=Shutdown
    fi
    if [[ "$state" == Shutdown ]]; then
        active_simulator="$simulator"
    fi
    printf 'Booting or connecting to simulator %s (%s)\n' "$simulator" "$state"
    python3 - "$simulator" "$state" "$app" "$bundle_id" <<'PYTHON'
import subprocess
import sys
import time

device, state, app, bundle_id = sys.argv[1:]
if state == "Shutdown":
    subprocess.run(["xcrun", "simctl", "boot", device], check=True, timeout=45)

# A newly created device must finish first-boot migration before installation.
# Capture diagnostics on failure rather than treating an unready device as an
# application crash.
subprocess.Popen(["open", "-a", "Simulator", "--args", "-CurrentDeviceUDID", device],
                 stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, start_new_session=True)
try:
    subprocess.run(["xcrun", "simctl", "bootstatus", device, "-b"], check=True, timeout=420)
except (subprocess.CalledProcessError, subprocess.TimeoutExpired):
    subprocess.run(["xcrun", "simctl", "list", "devices"], timeout=20)
    raise
for arguments in (
    ["install", device, app],
    ["launch", device, bundle_id],
):
    deadline = time.monotonic() + 180
    while True:
        try:
            subprocess.run(["xcrun", "simctl", *arguments], check=True, timeout=60)
            print(f"Simulator {arguments[0]} succeeded", flush=True)
            break
        except (subprocess.CalledProcessError, subprocess.TimeoutExpired):
            if time.monotonic() >= deadline:
                raise
            time.sleep(5)
PYTHON
    python3 Checks/capture-theme-previews.py "$simulator" "$bundle_id" "build/previews/$model"
    cleanup
    active_simulator=""
    fresh_simulator=""
done
