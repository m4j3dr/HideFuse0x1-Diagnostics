#!/bin/sh
# SPDX-License-Identifier: MIT
# Build an allowlisted module from a clean staging directory.
set -eu
cd "$(dirname "$0")"
export TZ=UTC0 LC_ALL=C
unset ZIPOPT
umask 022
version=$(sed -n 's/^version=//p' module.prop)
case "$version" in
    ''|*[!a-zA-Z0-9._-]*) printf '%s\n' 'Invalid module version' >&2; exit 1 ;;
esac
name="HideFuse0x1-Diagnostics-$version.zip"
mkdir -p dist
stage=$(mktemp -d dist/.stage.XXXXXXXX)
trap 'rm -rf "$stage"' EXIT
trap 'exit 1' HUP INT TERM
set -- module.prop customize.sh action.sh skip_mount LICENSE
for file do
    cp "$file" "$stage/$file"
done
(
    cd "$stage"
    chmod 0644 "$@"
    chmod 0755 action.sh
    touch -t 202601010000.00 "$@"
    # Use store mode to avoid variation between compression libraries.
    zip -X -0 -q "$name" "$@"
)
mv -f "$stage/$name" "dist/$name"
sha256sum "dist/$name"
