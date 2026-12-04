#!/usr/bin/env bash
# Builds the plugin against a local Apache JMeter installation without Maven.
#
# Example:
#   JMETER_HOME=/opt/apache-jmeter-5.6.3 ./build.sh
#   JMETER_HOME=/opt/apache-jmeter-5.6.3 ./build.sh --install
#
# JMETER_HOME and JAVA_HOME are used when the options are omitted.

set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
JMETER_HOME="${JMETER_HOME:-}"
JAVA_HOME="${JAVA_HOME:-}"
INSTALL=false

while [[ $# -gt 0 ]]; do
    case "$1" in
        --jmeter-home)
            JMETER_HOME="${2:-}"
            shift 2
            ;;
        --jdk-home)
            JAVA_HOME="${2:-}"
            shift 2
            ;;
        --install)
            INSTALL=true
            shift
            ;;
        -h|--help)
            sed -n '2,12p' "$0"
            exit 0
            ;;
        *)
            echo "Unknown option: $1" >&2
            exit 2
            ;;
    esac
done

if [[ -z "$JMETER_HOME" ]]; then
    echo "JMETER_HOME is required (environment variable or --jmeter-home)." >&2
    exit 2
fi
if [[ -z "$JAVA_HOME" ]]; then
    if command -v javac >/dev/null 2>&1; then
        JAVA_HOME="$(cd "$(dirname "$(command -v javac)")/.." && pwd)"
    fi
fi
if [[ -z "$JAVA_HOME" ]]; then
    echo "JAVA_HOME is required (environment variable or --jdk-home)." >&2
    exit 2
fi

JAVAC="$JAVA_HOME/bin/javac"
JAR="$JAVA_HOME/bin/jar"
CORE_JAR="$JMETER_HOME/lib/ext/ApacheJMeter_core.jar"

if [[ ! -x "$JAVAC" ]]; then
    echo "javac not found at $JAVAC" >&2
    exit 2
fi
if [[ ! -f "$CORE_JAR" ]]; then
    echo "ApacheJMeter_core.jar not found under $JMETER_HOME/lib/ext" >&2
    exit 2
fi
if ! compgen -G "$JMETER_HOME/lib/rsyntaxtextarea-*.jar" >/dev/null; then
    echo "rsyntaxtextarea jar not found under $JMETER_HOME/lib" >&2
    exit 2
fi

VERSION="$(grep -m1 -o '<version>[^<]*</version>' "$ROOT/pom.xml" | sed 's:</\?version>::g')"
if [[ -z "$VERSION" ]]; then
    echo "Unable to read the project version from pom.xml" >&2
    exit 2
fi

BUILD_DIR="$ROOT/build"
CLASSES_DIR="$BUILD_DIR/classes"
JAR_FILE="$BUILD_DIR/jmeter-xml-tcp-sampler-$VERSION.jar"
MANIFEST="$BUILD_DIR/MANIFEST.MF"

rm -rf "$BUILD_DIR"
mkdir -p "$CLASSES_DIR"

SOURCES=()
while IFS= read -r -d '' source; do
    SOURCES+=("$source")
done < <(find "$ROOT/src/main/java" -name '*.java' -print0)
if [[ ${#SOURCES[@]} -eq 0 ]]; then
    echo "No Java sources found." >&2
    exit 2
fi

case "$(uname -s)" in
    CYGWIN*|MINGW*|MSYS*)
        CLASSPATH_SEPARATOR=';'
        CLASSPATH_ROOT="$(cygpath -m "$JMETER_HOME")"
        ;;
    *)
        CLASSPATH_SEPARATOR=':'
        CLASSPATH_ROOT="$JMETER_HOME"
        ;;
esac
CLASSPATH="$CLASSPATH_ROOT/lib/*${CLASSPATH_SEPARATOR}$CLASSPATH_ROOT/lib/ext/*"
JAVAC_VERSION="$("$JAVAC" -version 2>&1)"
MAJOR="$(printf '%s\n' "$JAVAC_VERSION" | sed -E 's/.*javac (1\.)?([0-9]+).*/\2/')"
if [[ ! "$MAJOR" =~ ^[0-9]+$ ]]; then
    MAJOR=8
fi
COMPAT=(--release 8)
if (( MAJOR < 9 )); then
    COMPAT=(-source 8 -target 8)
fi

"$JAVAC" -encoding UTF-8 "${COMPAT[@]}" -classpath "$CLASSPATH" -d "$CLASSES_DIR" "${SOURCES[@]}"

if [[ -d "$ROOT/src/main/resources" ]]; then
    cp -R "$ROOT/src/main/resources/." "$CLASSES_DIR/"
fi

cat > "$MANIFEST" <<EOF
Manifest-Version: 1.0
Implementation-Title: JMeter XML TCP Sampler
Implementation-Version: $VERSION
Implementation-Vendor: ZalmonZhang

EOF

"$JAR" cfm "$JAR_FILE" "$MANIFEST" -C "$CLASSES_DIR" .

echo "Built $JAR_FILE"
if [[ "$INSTALL" == true ]]; then
    cp "$JAR_FILE" "$JMETER_HOME/lib/ext/"
    echo "Installed to $JMETER_HOME/lib/ext"
fi