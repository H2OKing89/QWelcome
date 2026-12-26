#!/usr/bin/env bash
set -eu
: "${ANDROID_HOME:?ANDROID_HOME must be set}"
cmdline_version=15859902
cmdline_sha256=4e4c464f145a7512b57d088ac6c278c03c9eea610886b35a5e0804e74eedf583
if [ ! -x "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" ]; then
  archive=$(mktemp)
  extract=$(mktemp -d)
  trap 'rm -f "$archive"; rm -rf "$extract"' EXIT
  curl --fail --location --retry 3 --retry-all-errors "https://dl.google.com/android/repository/commandlinetools-linux-${cmdline_version}_latest.zip" -o "$archive"
  printf '%s  %s\n' "$cmdline_sha256" "$archive" | sha256sum -c -
  unzip -q "$archive" -d "$extract"
  mkdir -p "$ANDROID_HOME/cmdline-tools"
  mv "$extract/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"
fi
sdkmanager="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
yes | "$sdkmanager" --sdk_root="$ANDROID_HOME" --licenses >/dev/null
"$sdkmanager" --sdk_root="$ANDROID_HOME" 'platform-tools' 'platforms;android-37.0' 'build-tools;36.0.0'
