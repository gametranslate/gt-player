#!/usr/bin/env bash
# Downloads the libretro cores bundled with GT Player into app/src/main/jniLibs.
# Source: libretro buildbot nightly builds. Re-run to update; note the date in THIRD_PARTY.md.
set -euo pipefail
cd "$(dirname "$0")/.."
CORES="mgba snes9x fceumm gambatte mednafen_wswan"
ABIS="arm64-v8a x86_64"
tmp=$(mktemp -d)
for abi in $ABIS; do
  mkdir -p "app/src/main/jniLibs/$abi"
  for c in $CORES; do
    curl -sfL -o "$tmp/$c.zip" "https://buildbot.libretro.com/nightly/android/latest/$abi/${c}_libretro_android.so.zip"
    unzip -oq "$tmp/$c.zip" -d "$tmp"
    mv "$tmp/${c}_libretro_android.so" "app/src/main/jniLibs/$abi/lib${c}_libretro_android.so"
    echo "$abi $c ok"
  done
done
rm -rf "$tmp"
