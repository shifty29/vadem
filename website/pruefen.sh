#!/bin/bash
# Baut die Website und prüft den Dienst dahinter: Zählen, Nachrichten, Auszug aus der Client.txt, Anmeldung. Braucht JDK 25 und Node.
set -e
cd "$(dirname "$0")/.."
JDK=${JDK:-$JAVA_HOME}
website/bauen.sh
klassen=$(mktemp -d)
"$JDK/bin/javac" --release 25 -encoding UTF-8 -Xlint:all -d "$klassen" website/dienst/*.java website/probe/Probe.java
node website/probe/auszug.mjs website/probe/client.txt "$klassen/auszug.gz"
"$JDK/bin/java" -Dstdout.encoding=UTF-8 -cp "$klassen" dienst.Probe "$klassen/auszug.gz"
rm -r "$klassen"
