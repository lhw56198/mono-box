#!/sbin/sh
export PATH="/data/adb/magisk:/data/adb/ksu/bin:/data/adb/ap/bin:/system/bin:/system/xbin:/vendor/bin"
module_dir="/data/adb/modules/mono_box"
[ -n "$(magisk -v 2>/dev/null | grep lite)" ] && module_dir=/data/adb/lite_modules/mono_box
controller="/data/adb/box/scripts/box.controller"
# Wait for system boot with a finite bound. No rt_tables or Wi-Fi polling.
(
    count=0
    while [ "$(getprop sys.boot_completed)" != 1 ] && [ "$count" -lt 120 ]; do sleep 2; count=$((count+1)); done
    [ "$(getprop sys.boot_completed)" = 1 ] || exit 0
    [ -x "$controller" ] || exit 0
    "$controller" boot
    [ -d "$module_dir" ] && inotifyd "$controller" "$module_dir" >/dev/null 2>&1 &
) &
