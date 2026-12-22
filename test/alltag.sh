#!/bin/bash
# Alltagstest in drei Durchläufen mit echten Neustarts
cd "$(dirname "$0")/.."
ordner=$(mktemp -d)
for phase in 1 2 3; do
  echo "--- Phase $phase"
  ./test.sh Everyday $phase "$ordner" || exit 1
done
rm -r "$ordner"
