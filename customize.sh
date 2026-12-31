#!/sbin/sh
SKIPUNZIP=1
ASH_STANDALONE=1
umask 077

[ "$BOOTMODE" = true ] || abort "Install via Magisk/KernelSU/APatch Manager"
[ "$KSU" = true ] || abort "This edition is designed for KernelSU Manager only"
if [ "$KSU" = true ] && [ "$KSU_VER_CODE" -lt 10670 ]; then abort "Update KernelSU first"; fi
if [ "$KSU" = true ] && [ "$KSU_VER_CODE" -lt 10683 ]; then
    service_dir="/data/adb/ksu/service.d"
else
    service_dir="/data/adb/service.d"
fi
box="/data/adb/box"
for path in "$box" "$box/scripts" "$box/bin" "$box/run" "$box/mihomo" "$service_dir"; do
    [ ! -L "$path" ] || abort "Symlinked runtime directory is not supported"
done
ui_print "- Mono Box Safe v6.6.1 (unofficial)"
unzip -qo "$ZIPFILE" -x 'META-INF/*' -d "$MODPATH" || abort "Module unzip failed"
. "$MODPATH/box/scripts/box.core"
. "$MODPATH/box/scripts/box.safe"
core_spec "$(getprop ro.product.cpu.abi)" || abort "Unsupported device ABI"
asset="$MODPATH/core-upstream/$CORE_FILE"
[ -s "$asset" ] && [ "$(hash_file "$asset")" = "$CORE_GZ_SHA" ] || abort "Bundled core SHA256 verification failed"
staged="$MODPATH/mihomo.verified"
gzip -dc "$asset" > "$staged" || abort "Core decompression failed"
[ "$(hash_file "$staged")" = "$CORE_SHA" ] || abort "Executable SHA256 verification failed"
chmod 700 "$staged" || abort "Core permission failed"
ui_print "- Official Mihomo v1.19.36 verified (archive + executable)"
# Stage before modifying existing data. Never execute old config.
load_safe_config "$box/scripts/box.config"
write_safe_config "$MODPATH/box/scripts/box.config" || abort "Cannot generate secure settings"
# Existing config and profiles are preserved; prior scripts and core are backed up once per install.
mkdir -p "$box/scripts" "$box/bin" "$box/run" "$box/mihomo" "$service_dir" || abort "Cannot prepare directory"
backup="$(mktemp -d "$box/backup-safe-XXXXXXXX")" || abort "Cannot create backup"
if [ -d "$box/scripts" ]; then cp -a "$box/scripts" "$backup/scripts" || abort "Cannot back up scripts"; fi
if [ -f "$box/bin/mihomo" ]; then cp -p "$box/bin/mihomo" "$backup/mihomo.old" || abort "Cannot back up old core"; fi
if [ -f "$box/mihomo/config.yaml" ]; then cp -p "$box/mihomo/config.yaml" "$backup/config.yaml" || abort "Cannot back up config"; fi
for old_service in /data/adb/service.d/box_service.sh /data/adb/ksu/service.d/box_service.sh; do
    if [ -f "$old_service" ]; then
        name="$(printf '%s' "$old_service" | tr '/' '_')"
        cp -p "$old_service" "$backup/$name" || abort "Cannot back up boot script"
    fi
done
ui_print "- Existing data and settings backed up"
# Replace scripts; old Wi-Fi policy helpers are no longer invoked.
for src in "$MODPATH"/box/scripts/*; do
    name="${src##*/}"
    cp -p "$src" "$box/scripts/.$name.new" && chmod 700 "$box/scripts/.$name.new" && mv -f "$box/scripts/.$name.new" "$box/scripts/$name" || abort "Script update failed; restore backup or reinstall"
done
if [ ! -f "$box/mihomo/config.yaml" ]; then
    cp "$MODPATH/box/mihomo/config.yaml" "$box/mihomo/config.yaml" || abort "Cannot create initial config"
fi
# Atomic replacement; prior running core is replaced on reboot, not stopped abruptly.
cp "$staged" "$box/bin/.mihomo.new" && chmod 700 "$box/bin/.mihomo.new" && [ "$(hash_file "$box/bin/.mihomo.new")" = "$CORE_SHA" ] && mv -f "$box/bin/.mihomo.new" "$box/bin/mihomo" || abort "Core installation failed"
# Remove only obsolete duplicate boot hook after backing it up.
for old_service in /data/adb/service.d/box_service.sh /data/adb/ksu/service.d/box_service.sh; do
    [ "$old_service" = "$service_dir/box_service.sh" ] || rm -f "$old_service"
done
cp "$MODPATH/box_service.sh" "$service_dir/.box_service.new" && chmod 700 "$service_dir/.box_service.new" && mv -f "$service_dir/.box_service.new" "$service_dir/box_service.sh" || abort "Boot hook install failed"
# Keep sensitive data root-only, and do not retain unused bundled binaries on-device.
set_perm_recursive "$box" 0 0 0700 0600
set_perm_recursive "$box/scripts" 0 0 0700 0700
set_perm "$box/scripts/box.config" 0 0 0600
set_perm "$box/bin/mihomo" 0 0 0700
set_perm "$service_dir/box_service.sh" 0 0 0700
rm -rf "$MODPATH/core-upstream" "$MODPATH/box" "$staged"
set_perm_recursive "$MODPATH" 0 0 0755 0644
set_perm "$MODPATH/action.sh" 0 0 0700
ui_print "- Local API password retained/generated (never printed)"
ui_print "- Reboot, then use Mono Network Helper for automatic switching"
ui_print "- Core update available manually via WebUI with official release SHA256"
