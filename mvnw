#!/bin/sh
# Lightweight Maven Wrapper (only-script style) for Linux/macOS/Docker
set -eu

BASE_DIR="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
PROPS_FILE="$BASE_DIR/.mvn/wrapper/maven-wrapper.properties"

DISTRIBUTION_URL="$(grep '^distributionUrl=' "$PROPS_FILE" | cut -d'=' -f2- | tr -d '\r')"
ZIP_NAME="$(basename "$DISTRIBUTION_URL")"
MAVEN_DIR_NAME="${ZIP_NAME%-bin.zip}"
WRAPPER_DISTS="$HOME/.m2/wrapper/dists"
MAVEN_HOME="$WRAPPER_DISTS/$MAVEN_DIR_NAME"

if [ ! -x "$MAVEN_HOME/bin/mvn" ]; then
    mkdir -p "$WRAPPER_DISTS"
    TMP_ZIP="$WRAPPER_DISTS/$ZIP_NAME"
    echo "Downloading $DISTRIBUTION_URL..."
    if command -v curl >/dev/null 2>&1; then
        curl -fsSL "$DISTRIBUTION_URL" -o "$TMP_ZIP"
    elif command -v wget >/dev/null 2>&1; then
        wget -qO "$TMP_ZIP" "$DISTRIBUTION_URL"
    else
        echo "Error: curl or wget is required to download Maven." >&2
        exit 1
    fi

    if command -v unzip >/dev/null 2>&1; then
        unzip -oq "$TMP_ZIP" -d "$WRAPPER_DISTS"
    elif command -v python3 >/dev/null 2>&1; then
        python3 -m zipfile -e "$TMP_ZIP" "$WRAPPER_DISTS"
    else
        echo "Error: unzip or python3 is required to extract $TMP_ZIP." >&2
        exit 1
    fi
    rm -f "$TMP_ZIP"
    chmod +x "$MAVEN_HOME/bin/mvn"
fi

exec "$MAVEN_HOME/bin/mvn" "$@"
