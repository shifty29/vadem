#!/bin/bash
# Übersetzt die Tests und startet einen davon: test.sh Klasse Angaben...
cd "$(dirname "$0")"
unset _JAVA_OPTIONS JAVA_TOOL_OPTIONS
JDK=${JDK:-$JAVA_HOME}
"$JDK/bin/javac" -encoding UTF-8 -cp out -d out-test test/*.java || exit 1
exec xvfb-run -a -s "-screen 0 1920x1200x24" "$JDK/bin/java" -Xmx4g --enable-native-access=ALL-UNNAMED -Dstdout.encoding=UTF-8 -cp out:out-test vadem."$@"
