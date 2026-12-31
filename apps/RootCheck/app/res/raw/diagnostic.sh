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
# RC2_READ_ONLY_EXTENSIONS
# The inventory is complete before any optional reads. A recovery request stops above.
printf 'RC/2\n'
# Read only the warranty bit. Never send unrelated boot parameters to the app.
warranty() {
  [ -n "$2" ] || return 0
  case "$2" in
    *[!0-9xX]*|?????????????????*) printf '%s=invalid\n' "$1" ;;
    *) printf '%s=%s\n' "$1" "$2" ;;
  esac
}
warranty knoxA "$(/system/bin/getprop ro.boot.warranty_bit)"
warranty knoxB "$(/system/bin/getprop ro.warranty_bit)"
if [ -r /proc/bootconfig ]; then
  /system/bin/grep -E '^[[:space:]]*androidboot[.]warranty_bit[[:space:]]*=' /proc/bootconfig |
  /system/bin/head -n 12 | while IFS= read -r arg; do
    bit=${arg#*=}
    bit=${bit#"${bit%%[![:space:]]*}"}
    bit=${bit%"${bit##*[![:space:]]}"}
    case "$bit" in \"*\") bit=${bit#\"}; bit=${bit%\"} ;; esac
    warranty knoxC "${bit:-invalid}"
  done
fi
if [ -r /proc/cmdline ]; then
  /system/bin/tr ' ' '\n' < /proc/cmdline | /system/bin/grep '^androidboot[.]warranty_bit=' |
  /system/bin/head -n 12 | while IFS= read -r arg; do
    bit=${arg#*=}
    case "$bit" in \"*\") bit=${bit#\"}; bit=${bit%\"} ;; esac
    warranty knoxD "${bit:-invalid}"
  done
fi

# Enumerate declarations only. Do not run scripts, load libraries or follow links.
# Cap the exchange, depth and directory work independently.
budget=0
visited=0
configs=0
emit_target() {
  if [ "$budget" -ge 3600 ] || [ "$permod" -ge 640 ]; then
    limited=1
    return 1
  fi
  budget=$((budget+1))
  permod=$((permod+1))
  printf '%s=%s\n' "$1" "$2"
}
read_conf() {
  if [ -L "$1" ] || [ ! -f "$1" ] || [ ! -r "$1" ] || [ "$configs" -ge 256 ]; then
    limited=1
    return
  fi
  configs=$((configs+1))
  cfg=$(/system/bin/head -c 16385 "$1")
  if [ "$?" != 0 ] || [ "${#cfg}" -gt 16384 ]; then limited=1; return; fi
  # Treat every file as inert text, including dollar signs, quotes and command substitutions.
  cr=$(printf '\r')
  newline='
'
  count_lines=0
  while [ -n "$cfg" ]; do
    count_lines=$((count_lines+1))
    if [ "$count_lines" -gt 900 ]; then limited=1; break; fi
    case "$cfg" in
      *"$newline"*) entry=${cfg%%"$newline"*}; cfg=${cfg#*"$newline"} ;;
      *) entry=$cfg; cfg='' ;;
    esac
    entry=${entry%"$cr"}
    [ "$permod" -lt 640 ] && [ "$budget" -lt 3600 ] || { limited=1; break; }
    case "$entry" in ''|'#'*) continue ;; esac
    if [ "$2" = prop ]; then
      case "$entry" in
        *=*) k=${entry%%=*} ;;
        *) limited=1; continue ;;
      esac
      case "$k" in ''|*[!A-Za-z0-9._-]*) limited=1; continue ;; esac
      case "$entry" in *[![:print:]]*) limited=1; continue ;; esac
      if [ "${#entry}" -gt 190 ]; then limited=1; continue; fi
      emit_target cfg "$entry"
    else
      # Only extract the service name. Paths and arguments are never sent.
      entry=${entry#"${entry%%[![:space:]]*}"}
      case "$entry" in service[[:space:]]*) rest=${entry#service} ;; *) continue ;; esac
      rest=${rest#"${rest%%[![:space:]]*}"}
      service=${rest%%[[:space:]]*}
      [ "$service" != "$rest" ] || continue
      case "$service" in ''|*[!A-Za-z0-9_.@+-]*) limited=1; continue ;; esac
      if [ "${#service}" -gt 96 ]; then limited=1; continue; fi
      emit_target svc "$service"
    fi
  done
  unset cfg entry rest
}
walk() {
  if [ "$3" -gt 12 ] || [ ! -r "$1" ] || [ ! -x "$1" ]; then limited=1; return; fi
  for node in "$1"/* "$1"/.[!.]* "$1"/..?*; do
    if [ "$visited" -ge 7200 ] || [ "$budget" -ge 3600 ] || [ "$permod" -ge 640 ] || [ "$localvis" -ge 1300 ]; then
      limited=1
      break
    fi
    if [ -L "$node" ]; then limited=1; continue; fi
    [ -e "$node" ] || continue
    visited=$((visited+1))
    localvis=$((localvis+1))
    leaf=${node##*/}
    case "$leaf" in ''|*[!a-zA-Z0-9_.,@+=-]*) limited=1; continue ;; esac
    dest=$2/$leaf
    if [ "${#dest}" -gt 180 ]; then limited=1; continue; fi
    if [ -d "$node" ]; then
      walk "$node" "$dest" "$(( $3 + 1 ))"
    elif [ -f "$node" ]; then
      if [ "$leaf" = .replace ]; then
        emit_target replace "$2"
      else
        emit_target target "$dest"
        case "$dest" in */etc/init/*.rc) read_conf "$node" rc ;; esac
      fi
    else
      limited=1
    fi
  done
}
scan_extra() {
  limited=0
  permod=0
  localvis=0
  path=$1/system.prop
  if [ -e "$path" ] || [ -L "$path" ]; then read_conf "$path" prop; fi
  if [ ! -e "$1/skip_mount" ] && [ ! -L "$1/skip_mount" ]; then
    for part in system vendor product system_ext odm oem; do
      path=$1/$part
      if [ -L "$path" ]; then
        if [ "$part" = system ]; then limited=1; fi
        continue
      fi
      [ -d "$path" ] && walk "$path" "/$part" 0
    done
  fi
  if [ -L "$1/initrc" ]; then limited=1
  elif [ -d "$1/initrc" ]; then
    for service_file in "$1"/initrc/*.rc; do
      [ -e "$service_file" ] || continue
      if [ "$configs" -ge 256 ]; then limited=1; break; fi
      read_conf "$service_file" rc
    done
  fi
  if [ "$limited" = 1 ]; then printf 'scope=partial\n'; else printf 'scope=ok\n'; fi
}

# Re-open only enabled directories. Never use an ID from module.prop as a path.
# Avoid splitting "|"-delimited shell patterns, which are alternations in mksh.
read_declared() {
  [ -f "$1" ] && [ ! -L "$1" ] && [ -r "$1" ] || return
  props=$(/system/bin/head -c 16385 "$1")
  if [ "$?" != 0 ] || [ "${#props}" -gt 16384 ]; then return; fi
  printf '%s\n' "$props" | (
    mid=''
    cnt=0
    cr=$(printf '\r')
    while IFS= read -r line; do
      case "$line" in
        id=*) mid=${line#id=}; mid=${mid%"$cr"}; cnt=$((cnt+1)) ;;
      esac
    done
    case "$mid" in
      ''|*[!a-zA-Z0-9_.-]*) ;;
      *) if [ "$cnt" = 1 ] && [ "${#mid}" -le 84 ]; then printf 'declared=%s\n' "$mid"; fi ;;
    esac
  )
}
if [ "$state" != unknown ] && [ -d "$base" ] && [ ! -L "$base" ] && [ -r "$base" ] && [ -x "$base" ]; then
  n=0
  for folder in "$base"/*; do
    [ -d "$folder" ] && [ ! -L "$folder" ] || continue
    key=${folder##*/}
    case "$key" in lost+found|modules_update) continue ;; esac
    [ "$n" -lt 128 ] || break
    n=$((n+1))
    case "$key" in ''|*[!a-zA-Z0-9_.-]*) continue ;; esac
    [ "${#key}" -le 84 ] && [ -x "$folder" ] && [ -r "$folder" ] || continue
    if [ -f "$folder/disable" ] || [ -f "$folder/remove" ]; then continue; fi
    printf 'owner=%s\n' "$key"
    read_declared "$folder/module.prop"
    scan_extra "$folder"
  done
fi
printf 'complete\n'
exit 0
