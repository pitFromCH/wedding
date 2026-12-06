# Schlanker statischer Webserver für die Platzhalter-Seite
# nginx (alpine-slim, ~12 MB), läuft ohne root auf Port 8080
# (EXPOSE 8080 ist bereits im Basis-Image gesetzt)
FROM nginxinc/nginx-unprivileged:1.27-alpine-slim

COPY --chown=nginx:nginx nginx.conf /etc/nginx/conf.d/default.conf
COPY --chown=nginx:nginx index.html /usr/share/nginx/html/index.html
COPY --chown=nginx:nginx img/ /usr/share/nginx/html/img/
