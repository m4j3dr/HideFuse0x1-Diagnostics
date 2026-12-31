LC_ALL=C
export LC_ALL
uid=$(/system/bin/id -u)
printf 'RC/1\nuid=%s\n' "$uid"
if [ "$uid" != 0 ]; then
  printf 'end\n'
  exit 0
fi

second=
while read -r key real effective rest; do
  case "$key" in
    Uid:) second=$effective; printf 'euid=%s\n' "$effective"; break ;;
  esac
done < /proc/self/status
if [ -n "$second" ] && [ "$second" != 0 ]; then
  printf 'end\n'
  exit 0
fi
# From here onward a failure concerns diagnostics, not the grant.
printf 'verified=1\n'

printf 'se=%s\n' "$(/system/bin/getenforce)"
enforced=''
if [ -r /sys/fs/selinux/enforce ]; then
  IFS= read -r enforced < /sys/fs/selinux/enforce
fi
printf 'policy=%s\n' "$enforced"
printf 'ready=%s\n' "$(/system/bin/getprop sys.boot_completed)"
boot=$(/system/bin/getprop sys.boot.reason)
[ -n "$boot" ] || boot=$(/system/bin/getprop ro.boot.bootreason)
case "$boot" in
 *kernel_panic*|*kernel-panic*|*kernelpanic*) tag=panic ;;
 *watchdog*|*wdog*) tag=watchdog ;;
 *thermal*) tag=thermal ;;
 reboot*|normal*|cold*|warm*|hard*|power_on*) tag=normal ;;
 *) tag=unknown ;;
esac
printf 'reason=%s\n' "$tag"
data=unknown
while read -r dev mount type opts rest; do
  if [ "$mount" = /data ]; then
    case ",$opts," in
      *,ro,*) data=ro ;;
      *,rw,*) data=rw ;;
    esac
  fi
done < /proc/mounts
printf 'data=%s\n' "$data"

base=/data/adb/modules
state=unknown
if [ -d "$base" ] && [ ! -L "$base" ] && [ -r "$base" ] && [ -x "$base" ]; then
  state=ok
  n=0
  for folder in "$base"/*; do
    [ -d "$folder" ] || continue
    [ -L "$folder" ] && { state=partial; continue; }
    key=${folder##*/}
    case "$key" in lost+found|modules_update) continue ;; esac
    if [ "$n" -ge 128 ]; then state=partial; break; fi
    n=$((n+1))
    disabled=0
    pending=0
    [ -f "$folder/disable" ] && disabled=1
    [ -f "$folder/remove" ] && pending=1
    p="$folder/module.prop"
    case "$key" in
      ''|*[!A-Za-z0-9_.-]*)
        printf 'mod=?|%s|%s|folder\n' "$disabled" "$pending"
        continue ;;
    esac
    if [ "${#key}" -gt 84 ]; then
      printf 'mod=?|%s|%s|folder\n' "$disabled" "$pending"
      continue
    fi
    if [ ! -x "$folder" ] || [ -L "$p" ]; then result=unreadable
    elif [ ! -f "$p" ]; then result=missing
    elif [ ! -r "$p" ]; then result=unreadable
    elif [ ! -s "$p" ]; then result=empty
    else
      result=ok
      mid=''
      cnt=0
      ver=''
      named=0
      cr=$(printf '\r')
      hascr=0
      props=$(/system/bin/head -c 16385 "$p")
      if [ "$?" != 0 ] || [ "${#props}" -gt 16384 ]; then result=unreadable
      else
        result=$(printf '%s\n' "$props" | (
          while IFS= read -r line; do
            case "$line" in *"$cr") hascr=1; line=${line%"$cr"} ;; esac
            case "$line" in
              id=*) mid=${line#id=}; cnt=$((cnt+1)) ;;
              name=?*) named=1 ;;
              versionCode=*) ver=${line#versionCode=} ;;
            esac
          done
          if [ "$cnt" != 1 ] || [ -z "$mid" ]; then result=identity
          elif [ "$mid" != "$key" ]; then result=mismatch
          elif [ "$named" != 1 ]; then result=name
          else
            case "$ver" in ''|*[!0-9]*) result=version ;; esac
            if [ "$hascr" = 1 ] && [ "$result" = ok ]; then result=lines; fi
          fi
          printf '%s' "$result"
        ))
        [ -n "$result" ] || result=unreadable
      fi
    fi
    printf 'mod=%s|%s|%s|%s\n' "$key" "$disabled" "$pending" "$result"
  done
fi
printf 'inventory=%s\n' "$state"
stage=/data/adb/modules_update
count=0
if [ -d "$stage" ] && [ -r "$stage" ] && [ -x "$stage" ] && [ ! -L "$stage" ]; then
  for f in "$stage"/*; do
    [ -d "$f" ] && [ ! -L "$f" ] || continue
    count=$((count+1))
    [ "$count" -ge 128 ] && break
  done
  printf 'staged=%s\n' "$count"
elif [ ! -e "$stage" ] && [ -x /data/adb ]; then
  printf 'staged=0\n'
fi
printf 'end\n'
exit 0
