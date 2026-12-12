#!/usr/bin/env bash
# Builds the site's colour table from the app's own colour code, and checks the contrast of every style.
#   tools/site-palette/run.sh          -> writes site/js/palette-data.js, then runs the contrast check
# Needs a JDK (javac/java) and the Gradle wrapper. Works even while the desktop app keeps its jar locked:
# it only uses the compiled classes.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
TMP="$(mktemp -d)"
cd "$ROOT"
./gradlew -q :shared:compileKotlinDesktop
SEP=":"; case "$(uname -s)" in MINGW*|MSYS*|CYGWIN*) SEP=";"; TMP="$(cygpath -m "$TMP")"; ROOT="$(cygpath -m "$ROOT")";; esac
./gradlew -q -I tools/site-palette/cp.gradle :shared:printCp -DcpOut="$TMP/cp.txt"
CP="$(cat "$TMP/cp.txt")${SEP}$ROOT/shared/build/classes/kotlin/desktop/main"
javac -nowarn -d "$TMP" -cp "$CP" tools/site-palette/Gen.java tools/site-palette/Check.java
java -cp "$CP${SEP}$TMP" Gen "$ROOT/site/js/palette-data.js"
java -cp "$CP${SEP}$TMP" Check | tail -1
