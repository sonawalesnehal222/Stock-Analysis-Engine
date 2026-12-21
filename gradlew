#!/usr/bin/env sh
# Lightweight bootstrap wrapper. Downloads the pinned Gradle distribution on first run.
set -eu
GRADLE_VERSION="8.13"
BASE="${GRADLE_USER_HOME:-$HOME/.gradle}/local-distributions"
DIST="$BASE/gradle-$GRADLE_VERSION"
BIN="$DIST/bin/gradle"
if [ ! -x "$BIN" ]; then
  mkdir -p "$BASE"
  ZIP="$BASE/gradle-$GRADLE_VERSION-bin.zip"
  echo "Downloading Gradle $GRADLE_VERSION..."
  if command -v curl >/dev/null 2>&1; then curl -fL "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip" -o "$ZIP"
  else echo "curl is required to download Gradle." >&2; exit 1; fi
  command -v unzip >/dev/null 2>&1 || { echo "unzip is required." >&2; exit 1; }
  unzip -q -o "$ZIP" -d "$BASE"
fi
exec "$BIN" "$@"
