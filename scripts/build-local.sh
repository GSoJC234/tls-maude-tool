#!/usr/bin/env bash
set -euo pipefail

TOOL_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TLS_ATTACKER_DIR="${TLS_ATTACKER_DIR:-$(cd "$TOOL_DIR/../TLS-Attacker" && pwd)}"
OVERLAY_DIR="$TOOL_DIR/build/mta-dsl-overlay"
mkdir -p "$TOOL_DIR/build"
BUILD_DIR="$(mktemp -d "$TOOL_DIR/build/.local-compile.XXXXXX")"
trap 'rm -rf "$BUILD_DIR"' EXIT

# Compile the TLS-Attacker reactor so the tester and runtime use the same API.
mvn -o -f "$TLS_ATTACKER_DIR/pom.xml" -pl TLS-Core -am -DskipTests clean package

UTILS_JAR="$TLS_ATTACKER_DIR/Utils/target/utils-6.1.7.jar"
TRANSPORT_JAR="$TLS_ATTACKER_DIR/Transport/target/transport-6.1.7.jar"
TLS_CORE_JAR="$TLS_ATTACKER_DIR/TLS-Core/target/tls-core-6.1.7.jar"
mkdir -p "$BUILD_DIR/classes" "$BUILD_DIR/deps" "$OVERLAY_DIR/context"
mvn -o -f "$TLS_ATTACKER_DIR/pom.xml" -pl TLS-Core -am \
  dependency:copy-dependencies -DincludeScope=runtime \
  -DoutputDirectory="$BUILD_DIR/deps"
cp "$UTILS_JAR" "$BUILD_DIR/deps/"
cp "$TRANSPORT_JAR" "$BUILD_DIR/deps/"
cp "$TLS_CORE_JAR" "$BUILD_DIR/deps/"
find "$TOOL_DIR/src" -type f -name '*.java' | LC_ALL=C sort > "$BUILD_DIR/sources.list"

javac -proc:none \
  -cp "$TOOL_DIR/jar/*:$BUILD_DIR/deps/*" \
  -d "$BUILD_DIR/classes" \
  @"$BUILD_DIR/sources.list"

jar --create --file "$BUILD_DIR/tls-maude-tool.jar" \
  -C "$BUILD_DIR/classes" . \
  -C "$TOOL_DIR/resources" . \
  -C "$TOOL_DIR/src" log4j2.xml

rm -rf "$OVERLAY_DIR/tls-attacker-lib"
mv "$BUILD_DIR/deps" "$OVERLAY_DIR/tls-attacker-lib"
cp "$BUILD_DIR/tls-maude-tool.jar" "$TOOL_DIR/tls-maude-tool.jar"
cp "$BUILD_DIR/tls-maude-tool.jar" "$OVERLAY_DIR/maude-tls-attacker.jar"
cp "$TOOL_DIR/scripts/run-test.sh" "$OVERLAY_DIR/context/run-test.sh"

echo "Built $TOOL_DIR/tls-maude-tool.jar against $TLS_CORE_JAR"
