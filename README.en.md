# Mono Box Safe

An independent ARM64 KernelSU fork of [Mono Box](https://github.com/LufsX/mono-box), derived from [box4magisk](https://github.com/CHIZI-0618/box4magisk). Licensed under GPLv3.

[Downloads](https://github.com/lhw56198/mono-box/releases/latest) · [Chinese guide](README.md)

Back up your settings, install the module ZIP in KernelSU, then reboot. Import a trusted Mihomo profile in WebUI. The initial example uses direct access. Install the optional config editor for root-assisted configuration and per-app routing, or the network monitor for network changes and live diagnostics. Keep the management API on loopback.

Run `sh build.sh` with Python 3, Node.js 24 and pnpm 11. Build each app with `gradle assembleRelease` in android/config or android/monitor using JDK 17, SDK 35 and Gradle 8.9. Sign APKs with your own key.
