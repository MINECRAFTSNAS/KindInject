#!/usr/bin/env sh
# KindInject - CLIENT INJECTOR launcher (Linux/macOS, for development). Needs JDK 21+.
HERE="$(cd "$(dirname "$0")" && pwd)"
AGENT="$HERE/../agent/MinecraftClientAgent.jar"
[ -f "$AGENT" ] || AGENT="$HERE/MinecraftClientAgent.jar"
JAVA="${KINDINJECT_JAVA:-${JAVA_HOME:+$JAVA_HOME/bin/}java}"
exec "$JAVA" -jar "$HERE/MinecraftInjector.jar" --agent "$AGENT" "$@"
