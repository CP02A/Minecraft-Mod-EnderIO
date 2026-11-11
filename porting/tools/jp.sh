#!/bin/bash
# Look up 26.3 class members with javap against the MDG-patched Minecraft jar.
# Usage: porting/tools/jp.sh <fully.qualified.Class> [grep-regex]
# Requires `./gradlew :enderio:compileJava` to have run once (creates the jar).
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
JAR="$ROOT/enderio/build/moddev/artifacts/minecraft-patched-26.3.0.102-merged.jar"
JP="${JAVAP:-$(ls -d "$HOME"/.gradle/jdks/*25*/bin 2>/dev/null | head -1)/javap}"
if [ -n "$2" ]; then "$JP" -cp "$JAR" "$1" 2>&1 | grep -E "$2"; else "$JP" -cp "$JAR" "$1" 2>&1; fi
