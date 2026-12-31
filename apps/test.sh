#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
# Host tests never use a real root manager. Fake su is the only command on
# the UI test process PATH. Session tests use a simulated process launcher.
set -euo pipefail
cd "$(dirname "$0")"
here=$PWD
if [[ $# -gt 1 || ( ${1:-} != "" && ${1:-} != --ui ) ]]; then
    echo "Usage: bash apps/test.sh [--ui]" >&2
    exit 2
fi
java_bin=$(command -v java)
compiler=(java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8)
(
    cd RootCheck
    mkdir -p work
    python3 tests/fixtures.py
)
[[ ${1:-} == --ui ]] || exit 0

[[ ! -d /system/bin && ! -L /system/bin/su ]] || { echo "Use a Linux host for UI tests." >&2; exit 1; }
libs=${ROBOLECTRIC_LIBS:-"$here/.deps"}
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
platform=${ANDROID_JAR:-"$sdk/platforms/android-35/android.jar"}
if [[ ! -f "$libs/robolectric-4.14.1.jar" || ! -f "$platform" ]]; then
    echo 'Set ANDROID_HOME and run python3 apps/test_deps.py first.' >&2
    exit 1
fi
libs=$(cd "$libs" && pwd)
platform=$(cd "$(dirname "$platform")" && pwd)/$(basename "$platform")
cd RootCheck
if [[ ! -f work/resources.apk || ! -d work/classes ]]; then
    echo 'Build RootCheck first with bash apps/build.sh' >&2
    exit 1
fi
pkg=dev.majed.rootcheck
rm -rf -- work/ui work/fake-bin
rm -f -- work/script-received
mkdir -p work/ui/com/android/tools work/fake-bin
printf 'android_merged_manifest=%s/app/AndroidManifest.xml\nandroid_resource_apk=%s/work/resources.apk\nandroid_custom_package=%s\n' \
    "$PWD" "$PWD" "$pkg" > work/ui/com/android/tools/test_config.properties
rm -f work/script-received work/compat-received
sed '/^# RC2_READ_ONLY_EXTENSIONS$/,$d' app/res/raw/diagnostic.sh >work/script-basic
printf 'exit 0\n' >>work/script-basic
cat >work/fake-bin/su <<'MOCK'
#!/bin/sh
printf 'requested\n' >> work/requests
/bin/sleep 0.45
[ "$#" -eq 0 ] || exit 1
/bin/cat > work/mock-request
if /usr/bin/cmp -s work/mock-request work/script-basic; then
    /bin/cat work/mock-request >work/compat-received
    /bin/cat work/basic
elif /usr/bin/cmp -s work/mock-request app/res/raw/diagnostic.sh; then
    /bin/cat work/mock-request >work/script-received
    /bin/cat work/data
else
    exit 10
fi
MOCK
chmod 700 work/fake-bin/su
cp="work/classes:work/ui:$(printf '%s:' "$libs"/*.jar)"
"${compiler[@]}" -classpath "$platform:$cp" -d work/ui tests/dev/majed/rootcheck/*Test.java
"$java_bin" -cp "$cp:$platform" org.junit.runner.JUnitCore "$pkg.SessionTest"
PATH="$PWD/work/fake-bin" "$java_bin" -Xmx2200m -Djava.awt.headless=true \
    -Drobolectric.offline=true -Drobolectric.dependency.dir="$libs" \
    -cp "$cp" org.junit.runner.JUnitCore "$pkg.ScreenTest" "$pkg.ReportTest"
cmp app/res/raw/diagnostic.sh work/script-received
cmp work/script-basic work/compat-received
