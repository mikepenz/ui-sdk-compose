#!/usr/bin/env bash
# Runs the commonTest suites of the :ui-sdk-* library modules on one Android device or emulator.
#
#   scripts/android-tests.sh emulator-5554            # all modules
#   scripts/android-tests.sh emulator-5554 compose    # one or more of: core compose components agent agent-protocol
#   FILTER=com.mikepenz.uisdk.compose.keys.KeysTest scripts/android-tests.sh emulator-5554 compose    # a class or class#method
#   NO_BUILD=1 ...    # run the APKs as built
#
# The serial is required and every adb call is pinned to it, so other attached devices are never touched. minSdk is 37.
# Use an emulator: the run changes the display size and density (see below).
# Logs: <module>/build/reports/androidDeviceTest/instrument.txt
set -euo pipefail

if [[ $# -lt 1 ]]; then
    echo "usage: $0 <adb serial> [core|compose|components|agent|agent-protocol ...]" >&2
    exit 2
fi
serial=$1
shift
modules=("${@:-core compose components agent agent-protocol}")
read -r -a modules <<<"${modules[*]}"

root=$(cd "$(dirname "$0")/.." && pwd)
adb=${ADB:-${ANDROID_HOME:-$HOME/Library/Android/sdk}/platform-tools/adb}

[[ $("$adb" -s "$serial" get-state) == device ]] || { echo "$serial is not ready" >&2; exit 2; }

tasks=()
for module in "${modules[@]}"; do tasks+=(":ui-sdk-$module:assembleAndroidDeviceTest"); done
[[ -n ${NO_BUILD:-} ]] || "$root/gradlew" -p "$root" -Pdev "${tasks[@]}"

# A sleeping or locked screen keeps activities from resuming.
"$adb" -s "$serial" shell 'input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard; svc power stayon true'

# The UI tests are written for the desktop test viewport: 1024x768 dp like the desktop one, one pixel per dp. The test runner
# (android-device-test/) gives every test activity that window; the display is overridden as well, for popup windows and the screen
# around it, and reset afterwards (a previous override on the device is not restored). NATIVE_DISPLAY=1 keeps the device's.
# A "not responding" dialog of any app on the device takes the window focus, which fails key tests, so those are hidden.
restore='settings delete global hide_error_dialogs'
"$adb" -s "$serial" shell 'settings put global hide_error_dialogs 1' >/dev/null
if [[ -z ${NATIVE_DISPLAY:-} ]]; then
    restore+='; wm size reset; wm density reset'
    "$adb" -s "$serial" shell 'wm size 1024x768; wm density 160'
fi
trap '"$adb" -s "$serial" shell "$restore" >/dev/null || true' EXIT

status=0
for module in "${modules[@]}"; do
    apk="$root/$module/build/outputs/apk/androidTest/ui-sdk-$module-androidTest.apk"
    package="com.mikepenz.uisdk.${module//-/.}.test"
    # The modules with UI tests share a runner that gives them all one viewport.
    runner=com.mikepenz.uisdk.androidtest.ViewportTestRunner
    [[ $module != core && $module != agent-protocol ]] || runner=androidx.test.runner.AndroidJUnitRunner
    log="$root/$module/build/reports/androidDeviceTest/instrument.txt"
    mkdir -p "$(dirname "$log")"
    "$adb" -s "$serial" install -r -t "$apk" >/dev/null
    "$adb" -s "$serial" shell am instrument -w -r ${FILTER:+-e class "'$FILTER'"} \
        "$package/$runner" >"$log"
    "$adb" -s "$serial" uninstall "$package" >/dev/null

    # One status code per finished test: 0 passed, -1 error, -2 failed, -3 ignored, -4 assumption failed.
    count() { grep -cE "^INSTRUMENTATION_STATUS_CODE: $1[[:space:]]*$" "$log" || true; }
    passed=$(count 0)
    failed=$(($(count -1) + $(count -2)))
    skipped=$(($(count -3) + $(count -4)))
    echo "$module: $passed passed, $failed failed, $skipped skipped"
    # A crashed process ends without the final code.
    if ((failed > 0 || passed == 0)) || ! grep -q '^INSTRUMENTATION_CODE: -1' "$log"; then
        status=1
        echo "$module: see $log" >&2
    fi
done
exit $status
