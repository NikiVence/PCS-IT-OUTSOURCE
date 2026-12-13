#!/bin/bash
# Local development on macOS: backend in Docker, Android on emulator or USB phone.
set -euo pipefail
cd "$(dirname "$0")"
mode="${1:-emulator}"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
if /usr/libexec/java_home -v 17 >/dev/null 2>&1; then
  export JAVA_HOME="$(/usr/libexec/java_home -v 17)"
elif [ -x "$HOME/Library/Java/JavaVirtualMachines/temurin-17-kr4/Contents/Home/bin/java" ]; then
  export JAVA_HOME="$HOME/Library/Java/JavaVirtualMachines/temurin-17-kr4/Contents/Home"
else
  echo 'Install JDK 17 or select the bundled JDK in Android Studio.' >&2; exit 1
fi
if [ ! -x "$ANDROID_HOME/platform-tools/adb" ]; then
  echo 'Install Android SDK with Android Studio (SDK Manager), or set ANDROID_HOME.' >&2; exit 1
fi
# local.properties contains only the machine-specific SDK path and is ignored by Git.
printf 'sdk.dir=%s\n' "$ANDROID_HOME" > local.properties
case "$mode" in
  build) exec ./gradlew testDebugUnitTest lintDebug assembleDebug ;;
  emulator|phone) ;;
  *) echo 'Usage: ./run.sh [emulator|phone|build]' >&2; exit 1 ;;
esac
if ! docker info >/dev/null 2>&1; then
  open -a Docker
  for attempt in $(seq 1 30); do
    if docker info >/dev/null 2>&1; then break; fi
    sleep 2
  done
fi
../backend/run.sh
adb="$ANDROID_HOME/platform-tools/adb"
if [ "$mode" = emulator ]; then
  serial="$($adb devices | awk '/^emulator-.*device$/ {print $1; exit}')"
  if [ -z "$serial" ]; then
    avd="${ITOUTSOURCE_AVD:-ITOutsource_API35}"
    if ! "$ANDROID_HOME/emulator/emulator" -list-avds | grep -Fxq "$avd"; then
      echo "Create an ARM64 Android emulator in Android Studio, then run: ITOUTSOURCE_AVD=your_avd ./run.sh" >&2; exit 1
    fi
    # Keep the emulator alive after this launcher/terminal session exits.
    python3 - "$ANDROID_HOME/emulator/emulator" "$avd" <<'PYTHON'
import subprocess
import sys
with open("/tmp/it-outsource-emulator.log", "ab", buffering=0) as log:
    subprocess.Popen(
        [sys.argv[1], "-avd", sys.argv[2], "-gpu", "swiftshader", "-feature", "-Vulkan",
         "-no-snapshot", "-dns-server", "8.8.8.8"],
        stdin=subprocess.DEVNULL, stdout=log, stderr=subprocess.STDOUT,
        start_new_session=True, close_fds=True,
    )
PYTHON
    serial=emulator-5554
  fi
  "$adb" -s "$serial" wait-for-device
  for attempt in $(seq 1 90); do
    if [ "$("$adb" -s "$serial" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; then break; fi
    sleep 2
  done
  ./gradlew assembleDebug
else
  serial="$($adb devices | awk '$2=="device" && $1 !~ /^emulator-/ {print $1; exit}')"
  if [ -z "$serial" ]; then echo 'Connect an Android phone with USB debugging enabled and allow this computer.' >&2; exit 1; fi
  "$adb" -s "$serial" reverse tcp:8080 tcp:8080
  ./gradlew -PITOUTSOURCE_DEBUG_API_URL=http://127.0.0.1:8080/api/ assembleDebug
fi
"$adb" -s "$serial" install -r app/build/outputs/apk/debug/app-debug.apk
"$adb" -s "$serial" shell am start -n ru.mirea.itoutsource.android.debug/ru.mirea.itoutsource.android.ui.LoginActivity
printf '\nDemo credentials: backend/demo-credentials.txt (in the repository root).\n'
