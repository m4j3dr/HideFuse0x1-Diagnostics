#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
# Host tests never use a real root manager. Fake su is the only command on
# the UI test process PATH. An empty directory tests the unavailable case.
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
    cd FuseCheck
    mkdir -p work/testcore
    "${compiler[@]}" -d work/testcore app/src/dev/majed/fusecheck/{Fuse,Reader}.java \
        tests/dev/majed/fusecheck/{Checks,AccessCheck}.java
    java -cp work/testcore dev.majed.fusecheck.Checks
    mock=$(mktemp -d "$PWD/work/su.XXXXXXXX")
    trap 'rm -rf -- "$mock"' EXIT
    check_access() {
        PATH="$mock" "$java_bin" -cp work/testcore dev.majed.fusecheck.AccessCheck "$1"
    }
    check_access NO_TOOL
    printf '#!/bin/sh\nexit 1\n' > "$mock/su"
    chmod 700 "$mock/su"
    check_access DENIED
    printf "#!/bin/sh\nprintf 'truncated'\n" > "$mock/su"
    check_access ERROR
)
(
    cd RootCheck
    mkdir -p work
    python3 tests/fixtures.py
)
[[ ${1:-} == --ui ]] || exit 0

libs=${ROBOLECTRIC_LIBS:-"$here/.deps"}
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
platform=${ANDROID_JAR:-"$sdk/platforms/android-35/android.jar"}
if [[ ! -f "$libs/robolectric-4.14.1.jar" || ! -f "$platform" ]]; then
    echo 'Set ANDROID_HOME and run python3 apps/test_deps.py first.' >&2
    exit 1
fi
libs=$(cd "$libs" && pwd)
platform=$(cd "$(dirname "$platform")" && pwd)/$(basename "$platform")
for name in FuseCheck RootCheck; do
    (
        cd "$name"
        if [[ ! -f work/resources.apk || ! -d work/classes ]]; then
            echo 'Build the apps first using bash apps/build.sh' >&2
            exit 1
        fi
        pkg="dev.majed.${name,,}"
        rm -rf -- work/ui work/fake-bin
        mkdir -p work/ui/com/android/tools work/fake-bin
        printf 'android_merged_manifest=%s/app/AndroidManifest.xml\nandroid_resource_apk=%s/work/resources.apk\nandroid_custom_package=%s\n' \
            "$PWD" "$PWD" "$pkg" > work/ui/com/android/tools/test_config.properties
        cat > work/fake-bin/su <<'MOCK'
#!/bin/sh
[ "$1" = "-c" ] || exit 1
printf 'requested\n' >> work/requests
/bin/sleep 0.45
MOCK
        tests=("$pkg.ScreenTest")
        if [[ $name == RootCheck ]]; then
            printf '/bin/cat work/data\n' >> work/fake-bin/su
            tests+=("$pkg.ReportTest")
        else
            cat >>work/fake-bin/su <<'MOCK'
printf '@KF1-root\n1\n@KF2\n1\n@KF3\nandroidboot.warranty_bit = "1"\n@KF4\n@KF-end\n'
MOCK
        fi
        chmod 700 work/fake-bin/su
        cp="work/classes:work/ui:$(printf '%s:' "$libs"/*.jar)"
        "${compiler[@]}" -classpath "$platform:$cp" -d work/ui tests/dev/majed/"${name,,}"/*Test.java
        PATH="$PWD/work/fake-bin" "$java_bin" -Xmx2200m -Djava.awt.headless=true \
            -Drobolectric.offline=true -Drobolectric.dependency.dir="$libs" \
            -cp "$cp" org.junit.runner.JUnitCore "${tests[@]}"
    )
done
