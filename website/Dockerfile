FROM eclipse-temurin:25-jdk AS bau
WORKDIR /vadem
COPY src src
COPY programm programm
COPY website website
RUN website/bauen.sh

FROM caddy:2-alpine
COPY website/Caddyfile /etc/caddy/Caddyfile
COPY --from=bau /vadem/website/out /srv
