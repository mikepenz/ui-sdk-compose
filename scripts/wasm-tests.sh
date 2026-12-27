#!/usr/bin/env bash
# Runs the commonTest suites of the :ui-sdk-* library modules as Kotlin/Wasm in headless Chrome.
# No npm or yarn: Gradle only compiles the test executables, scripts/wasm-tests.py runs them (python3 and Chrome).
#
#   scripts/wasm-tests.sh                 # all modules
#   scripts/wasm-tests.sh compose         # one or more of: core compose components agent agent-protocol
#
# FILTER="SwitchTest > clickToggles" narrows the run. CHROME selects the browser. Results: <module>/build/reports/wasmJsChromeTest/results.json
set -euo pipefail

root=$(cd "$(dirname "$0")/.." && pwd)
modules=("${@:-core compose components agent agent-protocol}")
read -r -a modules <<<"${modules[*]}"

tasks=()
for module in "${modules[@]}"; do
    tasks+=(":ui-sdk-$module:compileTestDevelopmentExecutableKotlinWasmJs")
    # The Compose modules draw with Skiko, which the test page loads next to the compiled module.
    [[ $module == core || $module == agent-protocol ]] || tasks+=(":ui-sdk-$module:unpackTestSkikoRuntimeForWasmJs")
done
"$root/gradlew" -p "$root" "${tasks[@]}"

exec python3 -I "$root/scripts/wasm-tests.py" "${modules[@]}"
