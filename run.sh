#!/usr/bin/env bash
# Compiles the shared core with plain javac and runs its tests. No Minecraft needed.
set -e
cd "$(dirname "$0")/.."
out="$(mktemp -d)"
javac -d "$out" core/src/main/java/id/parliot/core/*.java tests/Tests.java
java -cp "$out:core/src/main/resources" Tests "$@"
