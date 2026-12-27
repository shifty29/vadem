FROM eclipse-temurin:25-jdk AS bau
WORKDIR /vadem
COPY src src
COPY programm programm
COPY website website
RUN website/bauen.sh && javac --release 25 -encoding UTF-8 -d /dienst website/dienst/*.java

# Zählt Besuche und nimmt Nachrichten an
FROM eclipse-temurin:25-jre AS dienst
RUN useradd --system --uid 10001 dienst && mkdir /daten && chown dienst /daten
COPY --from=bau /dienst /dienst
COPY --from=bau /vadem/website/out/statisch/seiten.txt /vadem/website/out/statisch/auszug.txt /srv/statisch/
USER dienst
VOLUME /daten
CMD ["java", "-XX:+UseSerialGC", "-Xmx96m", "-Dstdout.encoding=UTF-8", "-cp", "/dienst", "dienst.Dienst"]

FROM caddy:2-alpine AS web
COPY website/Caddyfile /etc/caddy/Caddyfile
COPY --from=bau /vadem/website/out /srv
