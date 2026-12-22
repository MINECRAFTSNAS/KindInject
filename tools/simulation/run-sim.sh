#!/usr/bin/env bash
# Simulation harness (NOT real Minecraft). Builds stub classes that have exactly the obfuscated
# names/descriptors the adapters expect, runs a scripted game loop (tick, frames, RIGHT SHIFT,
# clicks, ESC), injects with the real injector + agent jars, and prints the outcome.
#
# usage: tools/simulation/run-sim.sh <1.21.11|1.8.9> <path-to-jdk-for-target> [path-to-jdk21-for-injector]
set -euo pipefail
VER="$1"; TJDK="$2"; IJDK="${3:-${JAVA_HOME:-}}"
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
case "$VER" in
  1.21.11) DIR="$ROOT/tools/simulation/v1_21_11"; L4J=2.25.2 ;;
  1.8.9)   DIR="$ROOT/tools/simulation/v1_8_9";   L4J=2.0-beta9 ;;
  *) echo "version must be 1.21.11 or 1.8.9"; exit 2 ;;
esac
mkdir -p "$DIR/lib" "$DIR/out" "$DIR/versions/$VER" "$DIR/game"
for a in log4j-api log4j-core; do
  [ -f "$DIR/lib/$a-$L4J.jar" ] || curl -sfL -o "$DIR/lib/$a-$L4J.jar" "https://repo1.maven.org/maven2/org/apache/logging/log4j/$a/$L4J/$a-$L4J.jar"
done
rm -rf "$DIR/out"/*
( cd "$DIR/src" && "$TJDK/bin/javac" -nowarn -cp "$DIR/lib/log4j-api-$L4J.jar" -d "$DIR/out" $(find . -name '*.java') )
cp "$DIR"/*.xml "$DIR/out/"; [ -f "$DIR/version.json" ] && cp "$DIR/version.json" "$DIR/out/"
( cd "$DIR/out" && "$TJDK/bin/jar" cf "$DIR/versions/$VER/$VER.jar" . )
CP="$DIR/lib/log4j-api-$L4J.jar:$DIR/lib/log4j-core-$L4J.jar:$DIR/versions/$VER/$VER.jar"
cd "$DIR/game"; rm -rf kindinject logs sim.go
"$TJDK/bin/java" -cp "$CP" net.minecraft.client.main.Main --username Sim --version "$VER" --gameDir "$DIR/game" --assetIndex x --accessToken FAKE > "$DIR/game.out" 2>&1 &
PID=$!; trap 'kill $PID 2>/dev/null || true' EXIT; sleep 2
"$IJDK/bin/java" -jar "$ROOT/build/injector/MinecraftInjector.jar" --agent "$ROOT/build/agent/MinecraftClientAgent.jar" --inject "$PID" | grep -E "^STAGE|^RESULT|legacy" || true
touch sim.go; sleep 6
grep -E "SIM|\[Sim\]|\[Client\]" "$DIR/game.out"
echo "--- [Client] lines in simulated logs/latest.log: $(grep -c '\[Client\]' logs/latest.log)"
