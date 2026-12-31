#!/system/bin/sh
# SPDX-License-Identifier: MIT
# On-demand report. The diagnostic path writes only to the console.
usage() {
    printf '%s\n' 'sh action.sh [--ar | --en | --help]' \
        'اللغة الافتراضية تتبع لغة الجهاز.' 'Uses the device language by default.'
}

[ "$#" -le 1 ] || { usage >&2; exit 2; }
case "${1-}" in
    --ar) language=ar ;;
    --en) language=en ;;
    --help|-h) usage; exit 0 ;;
    '') language=auto ;;
    *) usage >&2; exit 2 ;;
esac

# Prefer Android's platform tools when executed by a module manager.
if [ -x /system/bin/getprop ]; then
    props=/system/bin/getprop
    enforce=/system/bin/getenforce
elif command -v getprop >/dev/null 2>&1; then
    props=getprop
    enforce=getenforce
else
    printf '%s\n' 'Android getprop is required.' 'يتطلب الفحص أداة getprop في أندرويد.' >&2
    exit 1
fi

if [ "$language" = auto ]; then
    locale=$("$props" persist.sys.locale 2>/dev/null) || locale=
    if [ -z "$locale" ]; then
        locale=$("$props" ro.product.locale 2>/dev/null) || locale=
    fi
    case "$locale" in
        ar|ar-*|ar_*) language=ar ;;
        *) language=en ;;
    esac
fi

# Raw values are short ASCII tokens. Reject control codes and multi-line text.
LC_ALL=C
export LC_ALL
shown=0
total=0
field() {
    label=$1
    missing=Unavailable
    if [ "$language" = ar ]; then
        label=$2
        missing='غير متاح'
    fi
    if [ "$3" = SELinux ]; then
        value=$("$enforce" 2>/dev/null) || value=
    else
        value=$("$props" "$3" 2>/dev/null) || value=
    fi
    total=$((total + 1))
    case "$value" in
        ''|*[!a-zA-Z0-9._+-]*) value=$missing ;;
        *)
            if [ "${#value}" -gt 64 ]; then
                value=$missing
            else
                shown=$((shown + 1))
            fi ;;
    esac
    printf '%s  |  %s\n' "$label" "$value"
}

printf '%s\n' 'HideFuse0x1 Diagnostics'
if [ "$language" = ar ]; then
    printf '%s\n\n' 'حالة الإقلاع والنظام كما يعرضها أندرويد'
else
    printf '%s\n\n' 'Boot status and system information reported by Android'
fi

field 'Android version'     'إصدار أندرويد'         ro.build.version.release
field 'Security patch'      'تاريخ تصحيح الأمان'    ro.build.version.security_patch
field 'Knox Warranty Bit'   'مؤشر ضمان Knox'        ro.boot.warranty_bit
field 'Verified Boot'       'الإقلاع المتحقّق منه'    ro.boot.verifiedbootstate
field 'VBMeta device state' 'حالة الجهاز في VBMeta' ro.boot.vbmeta.device_state
field 'Flash lock flag'     'مؤشر قفل التفليش'       ro.boot.flash.locked
field 'SELinux'             'وضع SELinux'           SELinux

if [ "$language" = ar ]; then
    printf '\nالقراءات المتاحة  %s/%s\n' "$shown" "$total"
    printf '%s\n' 'العدد يبيّن توفّر القراءات فقط. لا يؤكد حالة الفيوز المادي أو سلامة الجهاز.'
else
    printf '\nAvailable readings  %s/%s\n' "$shown" "$total"
    printf '%s\n' 'This count measures availability only. It cannot verify the physical eFuse or device integrity.'
fi
