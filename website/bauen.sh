#!/bin/bash
# Schreibt die fertige Website nach website/out
set -e
cd "$(dirname "$0")/.."
JDK=${JDK:-$JAVA_HOME}
rm -rf website/out
klassen=$(mktemp -d)
"$JDK/bin/javac" --release 25 -encoding UTF-8 -Xlint:all,-restricted -d "$klassen" src/vadem/*.java website/Seite.java
"$JDK/bin/java" -Djava.awt.headless=true -Dstdout.encoding=UTF-8 -cp "$klassen" vadem.Seite
rm -r "$klassen"
