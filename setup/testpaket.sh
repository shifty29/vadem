#!/bin/bash
# Baut ein Testpaket, das ohne Installation läuft: setup/testpaket.sh ZIELORDNER
# Darin liegen „Vadem testen.bat“ und das Programm. Am installierten Vadem ändert es nichts.
set -e
cd "$(dirname "$0")/.."
./build.sh
version=$(sed -n 's/.*VERSION = "\([^"]*\)".*/\1/p' src/vadem/App.java)
name="Vadem $version Test"
ziel="$1/$name"
[ ! -e "$ziel" ] || { echo "Gibt es schon: $ziel"; exit 1; }
mkdir -p "$ziel"
git archive HEAD programm | tar -x -C "$ziel"
cp programm/Vadem.jar "$ziel/programm/"
# Eine Startdatei ohne Windows-Zeilenenden findet ihre Sprungmarken nicht zuverlässig.
sed 's/\r$//; s/$/\r/' "setup/Vadem testen.bat" > "$ziel/Vadem testen.bat"
(cd "$1" && zip -qr "$name.zip" "$name")
echo "Fertig: $1/$name.zip"
