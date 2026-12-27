#!/bin/bash
# Sagt Bing und den anderen Suchmaschinen von IndexNow, dass die Seiten neu sind. Nach dem Einspielen aufrufen. Google nimmt nicht teil.
set -e
seite=https://vadem.marvinlorek.de
schluessel=$(sed -n 's/.*INDEX_KEY = "\([^"]*\)".*/\1/p' "$(dirname "$0")/Seite.java")
adressen=$(curl -fsS "$seite/sitemap.xml" | grep -o '<loc>[^<]*' | sed 's/<loc>\(.*\)/"\1"/' | paste -sd,)
curl -sS -o /dev/null -w 'Antwort %{http_code}\n' -H 'Content-Type: application/json; charset=utf-8' https://api.indexnow.org/indexnow \
  -d "{\"host\":\"${seite#https://}\",\"key\":\"$schluessel\",\"urlList\":[$adressen]}"
