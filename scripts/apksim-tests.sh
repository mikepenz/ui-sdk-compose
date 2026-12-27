#!/usr/bin/env bash
# Runs the commonTest suites of the :ui-sdk-* library modules on `android apksim` (headless Android processes on the Mac: no
# emulator, no adb), split into shards that run in parallel.
#
#   scripts/apksim-tests.sh                    # all modules, 4 shards
#   scripts/apksim-tests.sh compose agent      # one or more of: core compose components agent agent-protocol
#   SHARDS=2 scripts/apksim-tests.sh           # ~550 MB per shard
#   FILTER=com.mikepenz.uisdk.compose.keys.KeysTest scripts/apksim-tests.sh compose    # a class or class#method
#
# Env also: NO_BUILD=1 (use the APKs as built), TIMEOUT (seconds per shard, 1200).
# apksim is a hidden preview of the Android CLI (tried with 1.1.17205650); its first use downloads its pack. It runs the APK
# as an ordinary Mac process. Logs: <module>/build/reports/androidDeviceTest/apksim-<shard>.txt
set -uo pipefail

all=(core compose components agent agent-protocol)
modules=("$@")
((${#modules[@]})) || modules=("${all[@]}")
for module in "${modules[@]}"; do
    [[ " ${all[*]} " == *" $module "* ]] || { echo "usage: $0 [${all[*]}]" >&2; exit 2; }
done
shards=${SHARDS:-4}
[[ $shards =~ ^[1-9][0-9]*$ ]] || { echo "SHARDS must be a positive number" >&2; exit 2; }

root=$(cd "$(dirname "$0")/.." && pwd)
export ANDROID_CLI_APKSIM=1 DROIDSIM_HEADLESS=1 DROIDSIM_ANR_TIMEOUT=30
sim() { android apksim -- "$@"; }

if [[ -z ${NO_BUILD:-} ]]; then
    tasks=()
    for module in "${modules[@]}"; do tasks+=(":ui-sdk-$module:assembleAndroidDeviceTest"); done
    "$root/gradlew" -p "$root" -Pdev "${tasks[@]}" || exit
fi

# The instances are this run's own: the process id keeps parallel runs apart, and only they are stopped and deleted.
prefix=uisdk-$$
cleanup() {
    local pids
    trap '' INT TERM HUP # A second signal must not cut this short.
    pids=$(jobs -p)
    # shellcheck disable=SC2086
    [[ -z $pids ]] || kill $pids 2>/dev/null
    pkill -TERM -f "(--instance |/run/)$prefix-[0-9]+( |/|\$)" && sleep 2
    pkill -KILL -f "(--instance |/run/)$prefix-[0-9]+( |/|\$)"
    rm -rf "$HOME/.apksim/run/$prefix"-*
}
trap cleanup EXIT
trap 'exit 130' INT TERM HUP
# Ignored, not trapped: a reader that went away (`| head`) must neither kill the run before it cleans up nor interrupt the cleanup.
trap '' PIPE

run_shard() { # module shard log
    local module=$1 apk="$root/$1/build/outputs/apk/androidTest/ui-sdk-$1-androidTest.apk" out
    local package="com.mikepenz.uisdk.${module//-/.}.test" runner=androidx.test.runner.AndroidJUnitRunner
    # The modules with UI tests share a runner that gives them all one viewport.
    [[ $module == core || $module == agent-protocol ]] || runner=com.mikepenz.uisdk.androidtest.ViewportTestRunner
    out=$(sim install --instance "$prefix-$2" "$apk" 2>&1)
    grep -q '^Success' <<<"$out" || { echo "install failed: $out" >"$3"; return 1; }
    sim am --instance "$prefix-$2" instrument -w -r --timeout "${TIMEOUT:-1200}" \
        -e numShards "$shards" -e shardIndex "$2" ${FILTER:+-e class "$FILTER"} "$package/$runner" >"$3" 2>&1
}

status=0
for module in "${modules[@]}"; do
    reports="$root/$module/build/reports/androidDeviceTest"
    mkdir -p "$reports"
    rm -f "$reports"/apksim-*.txt
    start=$SECONDS
    for ((shard = 0; shard < shards; shard++)); do
        run_shard "$module" "$shard" "$reports/apksim-$shard.txt" &
    done
    wait

    logs=()
    for ((shard = 0; shard < shards; shard++)); do logs+=("$reports/apksim-$shard.txt"); done
    # One status code per finished test: 0 passed, -1 error, -2 failed, -3 ignored, -4 assumption failed.
    count() { cat "${logs[@]}" | grep -cE "^INSTRUMENTATION_STATUS_CODE: ($1)[[:space:]]*$"; }
    passed=$(count 0)
    failed=$(count '-1|-2')
    skipped=$(count '-3|-4')
    echo "$module: $passed passed, $failed failed, $skipped skipped, $((SECONDS - start))s"
    awk -F= '/^INSTRUMENTATION_STATUS: class=/ { c = $2 } /^INSTRUMENTATION_STATUS: test=/ { t = $2 }
        /^INSTRUMENTATION_STATUS_CODE: -[12]/ { print "  " c "#" t }' "${logs[@]}"
    ok=$((failed == 0 && passed > 0))
    # `am instrument` exits 0 on failures, and a crashed process ends without the final code.
    for log in "${logs[@]}"; do
        grep -q '^INSTRUMENTATION_CODE: -1' "$log" || { ok=0; echo "$module: incomplete run, see $log" >&2; }
    done
    ((ok)) || { status=1; echo "$module: logs in $reports" >&2; }
done
exit $status
