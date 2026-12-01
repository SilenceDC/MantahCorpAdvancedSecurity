#!/usr/bin/env bash
set -euo pipefail

GRADLE_VERSION="9.2.1"
TOOLS_ROOT="${XDG_CACHE_HOME:-$HOME/.cache}/mantahcorp-build-tools"
GRADLE_ROOT="$TOOLS_ROOT/gradle-$GRADLE_VERSION"
GRADLE_BIN="$GRADLE_ROOT/bin/gradle"
ZIP_PATH="$TOOLS_ROOT/gradle-$GRADLE_VERSION-bin.zip"

if ! command -v java >/dev/null 2>&1 || ! command -v javac >/dev/null 2>&1; then
  echo "A Java 21 JDK is required (java and javac)." >&2
  exit 1
fi
JAVA_VERSION="$(java -version 2>&1 | head -n 1)"
JAVAC_VERSION="$(javac -version 2>&1)"
if [[ "$JAVA_VERSION" != *'21.'* || "$JAVAC_VERSION" != 'javac 21.'* ]]; then
  echo "Java 21 is required. Detected: $JAVA_VERSION / $JAVAC_VERSION" >&2
  exit 1
fi

# Prefer system Gradle when it exactly matches the project's pinned version.
if command -v gradle >/dev/null 2>&1 && gradle --version | grep -q "Gradle $GRADLE_VERSION"; then
  GRADLE_CMD="gradle"
else
  mkdir -p "$TOOLS_ROOT"
  if [[ ! -x "$GRADLE_BIN" ]]; then
    echo "Downloading Gradle $GRADLE_VERSION..."
    if ! curl -fL "https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip" -o "$ZIP_PATH"; then
      echo "Could not download Gradle $GRADLE_VERSION. Check your internet connection or install the matching Gradle version." >&2
      exit 1
    fi
    unzip -q -o "$ZIP_PATH" -d "$TOOLS_ROOT"
    rm -f "$ZIP_PATH"
  fi
  GRADLE_CMD="$GRADLE_BIN"
fi

cd "$(dirname "$0")"
"$GRADLE_CMD" --no-daemon clean build
mkdir -p dist
cp build/libs/mantahcorptech-0.1.0-alpha1.jar dist/
echo "SUCCESS: $(pwd)/dist/mantahcorptech-0.1.0-alpha1.jar"
