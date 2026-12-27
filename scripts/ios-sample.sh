#!/bin/sh
# Builds the sample for the iOS simulator and, given a booted simulator's id, installs it. Apple silicon, Xcode's command
# line tools only: the Compose framework from Gradle, the Swift shell in sample/iosApp compiled with swiftc.
#
#   scripts/ios-sample.sh [simulator-udid]
#   SIMCTL_CHILD_UI_SDK_AGENT_TOKEN=... xcrun simctl launch <udid> com.mikepenz.uisdk.sample
set -eu
cd "$(dirname "$0")/.."

# A developer app: with the agent. A build you hand out leaves -PsampleAgent away.
./gradlew :sample:linkDebugFrameworkIosSimulatorArm64 -PsampleAgent --console=plain

frameworks=sample/build/bin/iosSimulatorArm64/debugFramework
app=sample/build/iosApp/Sample.app
rm -rf "$app"
mkdir -p "$app/Frameworks"
cp sample/iosApp/Info.plist "$app/"
cp -R "$frameworks/SampleKit.framework" "$app/Frameworks/"
xcrun -sdk iphonesimulator swiftc sample/iosApp/App.swift -parse-as-library \
    -target arm64-apple-ios18.0-simulator \
    -F "$frameworks" -framework SampleKit \
    -Xlinker -rpath -Xlinker @executable_path/Frameworks \
    -o "$app/Sample"
codesign --force --sign - "$app/Frameworks/SampleKit.framework"
codesign --force --sign - "$app"
echo "$app"

if [ "$#" -gt 0 ]; then
    xcrun simctl install "$1" "$app"
fi
