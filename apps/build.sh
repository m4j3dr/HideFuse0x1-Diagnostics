#!/usr/bin/env bash
# SPDX-License-Identifier: MIT
# Build with the Android SDK command-line tools. No Gradle or network required.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
bt=${ANDROID_BUILD_TOOLS:-"$sdk/build-tools/35.0.0"}
platform=${ANDROID_JAR:-"$sdk/platforms/android-35/android.jar"}

keystore=""
if (( $# )); then
    if [[ $# != 3 || $1 != --sign || ! -f $2 || -z $3 ]]; then
        printf 'Usage: bash apps/build.sh [--sign KEYSTORE ALIAS]\n' >&2
        exit 2
    fi
    keystore=$(cd "$(dirname "$2")" && pwd)/$(basename "$2")
    alias_name=$3
fi
for required in "$platform" "$bt"/{aapt2,d8,zipalign,apksigner,core-lambda-stubs.jar}; do
    if [[ ! -f $required ]]; then
        printf 'Missing %s. Set ANDROID_HOME or ANDROID_BUILD_TOOLS and ANDROID_JAR.\n' "$required" >&2
        exit 1
    fi
done
for cmd in java zip sha256sum; do
    command -v "$cmd" >/dev/null || { echo "$cmd is required" >&2; exit 1; }
done
bt=$(cd "$bt" && pwd)
platform=$(cd "$(dirname "$platform")" && pwd)/$(basename "$platform")
unset ZIPOPT ZIP
for name in FuseCheck RootCheck; do
    (
        cd "$here/$name"
        printf 'Building %s\n' "$name"
        mkdir -p work out
        # Clean only generated output so deleted classes cannot enter the next build.
        rm -rf -- work/classes work/dex work/generated
        mkdir work/classes work/dex work/generated
        rm -f work/{resources.zip,resources.apk,unaligned.apk}
        "$bt/aapt2" compile --dir app/res -o work/resources.zip
        "$bt/aapt2" link -I "$platform" --manifest app/AndroidManifest.xml \
            --java work/generated -o work/resources.apk work/resources.zip
        mapfile -d '' -t sources < <(find app/src work/generated -type f -name '*.java' -print0)
        java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 \
            -source 8 -target 8 -g:none -Xlint:-options \
            -bootclasspath "$bt/core-lambda-stubs.jar:$platform" -d work/classes "${sources[@]}"
        mapfile -d '' -t classes < <(find work/classes -type f -name '*.class' -print0)
        "$bt/d8" --release --min-api 28 --lib "$platform" --output work/dex "${classes[@]}"
        cp work/resources.apk work/unaligned.apk
        (cd work/dex && zip -X -q ../unaligned.apk classes.dex)
        unsigned="out/$name-unsigned.apk"
        "$bt/zipalign" -f 4 work/unaligned.apk "$unsigned"
        "$bt/zipalign" -c 4 "$unsigned"
        sha256sum "$unsigned"
        if [[ -n ${keystore:-} ]]; then
            # apksigner prompts on the terminal. No password goes into the project.
            signed="out/$name-local.apk"
            "$bt/apksigner" sign --ks "$keystore" --ks-key-alias "$alias_name" \
                --out "$signed" "$unsigned"
            "$bt/apksigner" verify --verbose "$signed"
            "$bt/zipalign" -c 4 "$signed"
            sha256sum "$signed"
        fi
    )
done
