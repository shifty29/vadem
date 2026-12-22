#!/bin/bash
# Übersetzt das Programm nach out und packt es in programm/Vadem.jar
set -e
cd "$(dirname "$0")"
unset _JAVA_OPTIONS JAVA_TOOL_OPTIONS
JDK=${JDK:-$JAVA_HOME}
"$JDK/bin/javac" --release 25 -encoding UTF-8 -Xlint:all,-restricted -d out src/vadem/*.java
"$JDK/bin/jar" --create --file programm/Vadem.jar --manifest setup/manifest.txt -C out vadem
