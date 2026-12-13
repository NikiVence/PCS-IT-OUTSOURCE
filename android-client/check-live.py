#!/usr/bin/env python3
"""Opt-in checks against the local, non-production backend and a running emulator.
Reads ignored demo credentials; never logs them or stores them in test source.
Creates only QA records; own requests are deleted, own accounts/categories disabled.
"""
from pathlib import Path
import os
import shlex
import subprocess
import sys

ROOT = Path(__file__).resolve().parent
SDK = Path(os.environ.get("ANDROID_HOME", Path.home() / "Library/Android/sdk"))
ADB = str(SDK / "platform-tools/adb")
REPORTS = ROOT / "app/build/reports/live"
REPORTS.mkdir(parents=True, exist_ok=True)


def run(args, **kwargs):
    return subprocess.run(args, cwd=ROOT, check=True, **kwargs)


def main():
    credentials_file = ROOT.parent / "backend/demo-credentials.txt"
    if not credentials_file.exists():
        sys.exit("Start ../backend/run.sh first; local demo credentials are missing.")
    credentials = dict(line.split("=", 1) for line in credentials_file.read_text().splitlines() if "=" in line)
    password = credentials.get("demo_admin")
    if not password:
        sys.exit("No demo_admin entry in the local credentials file.")
    devices = run([ADB, "devices"], capture_output=True, text=True).stdout.splitlines()
    emulators = [line.split()[0] for line in devices if line.startswith("emulator-") and line.split()[-1] == "device"]
    if len(emulators) != 1:
        sys.exit("Start one Android emulator first (./run.sh), then retry.")
    adb = [ADB, "-s", emulators[0]]
    env = dict(os.environ)
    if not env.get("JAVA_HOME"):
        java = subprocess.run(["/usr/libexec/java_home", "-v", "17"], capture_output=True, text=True)
        fallback = Path.home() / "Library/Java/JavaVirtualMachines/temurin-17-kr4/Contents/Home"
        env["JAVA_HOME"] = java.stdout.strip() if java.returncode == 0 else str(fallback)
    run([str(ROOT / "gradlew"), "assembleDebug", "assembleDebugAndroidTest"], env=env)
    for apk in ["app/build/outputs/apk/debug/app-debug.apk", "app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"]:
        run(adb + ["install", "-r", str(ROOT / apk)])

    runner = "ru.mirea.itoutsource.android.debug.test/androidx.test.runner.AndroidJUnitRunner"
    results = []

    def instrument(extra):
        remote = ["am", "instrument", "-w", *extra, runner]
        result = subprocess.run(adb + ["shell", shlex.join(remote)], capture_output=True, text=True)
        output = (result.stdout + result.stderr).replace(password, "[REDACTED]")
        print(output)
        results.append(output)
        (REPORTS / "results.txt").write_text("\n".join(results))
        if result.returncode or "FAILURES!!!" in output or "INSTRUMENTATION_FAILED" in output or "OK (" not in output:
            sys.exit("Android checks failed; see app/build/reports/live/results.txt")

    instrument(["-e", "username", "demo_admin", "-e", "password", password])
    test_class = "ru.mirea.itoutsource.android.SessionRestorationTest"
    instrument(["-e", "class", test_class + "#prepare", "-e", "phase", "prepare", "-e", "username", "demo_admin", "-e", "password", password])
    run(adb + ["shell", "am", "force-stop", "ru.mirea.itoutsource.android.debug"])
    instrument(["-e", "class", test_class + "#restore", "-e", "phase", "restore"])
    screenshot = run(adb + ["exec-out", "run-as", "ru.mirea.itoutsource.android.debug", "cat", "files/kr4-main.png"], capture_output=True).stdout
    (REPORTS / "main.png").write_bytes(screenshot)
    print("Live checks passed. Report: app/build/reports/live/results.txt")


if __name__ == "__main__":
    main()
