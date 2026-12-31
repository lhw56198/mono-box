#!/system/bin/sh
# Only stop our verified-path process and remove our boot hooks. Keep data and backups.
if [ -x /data/adb/box/scripts/box.service ]; then /data/adb/box/scripts/box.service stop >/dev/null 2>&1; fi
rm -f /data/adb/service.d/box_service.sh /data/adb/ksu/service.d/box_service.sh
