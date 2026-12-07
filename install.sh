#!/usr/bin/env bash
# Build (if needed) and install Presenter Remote on a USB-connected phone.
set -e
cd "$(dirname "$0")"
export JAVA_HOME="$HOME/Android/jdk" ANDROID_HOME="$HOME/Android/Sdk"
ADB="$ANDROID_HOME/platform-tools/adb"
./gradlew assembleDebug -q --console=plain
"$ADB" wait-for-device
"$ADB" install -r app/build/outputs/apk/debug/app-debug.apk
"$ADB" shell am start -n com.presenterremote.app/.MainActivity
echo "Installed. Unplug the phone, then pair it from the laptop's Bluetooth settings."
