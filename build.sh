#!/usr/bin/env sh
set -eu
# Place the ARM64 exact official GZ assets in core-upstream/ first.
cd "$(dirname "$0")"
python3 fetch_verified_cores.py
cd webui
pnpm install --frozen-lockfile
pnpm run build
cd ..
python3 package_module.py
