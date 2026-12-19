# syntax=docker/dockerfile:1
# Hochzeits-App: mehrstufiges Image ohne Tests (Tests laufen vorher in build-release).
# Basis-Images fix, nie latest.

# --- Stage build: Jar bauen (nativ auf der Build-Plattform, das Jar ist plattformneutral) ---
FROM --platform=$BUILDPLATFORM eclipse-temurin:25-jdk-alpine-3.24 AS build
WORKDIR /workspace
COPY mvnw pom.xml ./
COPY .mvn/ .mvn/
COPY src/main/ src/main/
# Platzhalter fuer / (pom.xml uebernimmt ihn nach classpath:platzhalter/), ohne die *.tar
COPY platzhalter/index.html platzhalter/
COPY platzhalter/img/ platzhalter/img/
RUN --mount=type=cache,target=/root/.m2 \
    sh ./mvnw -B -q package -DskipTests \
 && cp target/hochzeit-*.jar app.jar \
 && java -Djarmode=tools -jar app.jar extract --destination /extracted

# --- Stage jre: schlanke Runtime per jlink (auf der Zielplattform) ---
# JEP 493: Temurin 25 hat keine JMODs, jlink linkt aus dem laufenden JDK. Darum
# laeuft diese Stage auf der Zielplattform (arm64 via QEMU).
FROM eclipse-temurin:25-jdk-alpine-3.24 AS jre
COPY --from=build /extracted /extracted
# jdeps uebersieht reflektiv geladene Module, darum feste Zusatzliste:
#   java.naming      JNDI-Lookups (Hikari, Spring)
#   java.management  JMX (Hikari-MBeans, Spring)
#   jdk.unsupported  sun.misc.Unsafe (diverse Bibliotheken)
#   jdk.localedata   Datums-/Zahlformate de/fr/it/en (it-CH, fr-CH), siehe --include-locales
#   jdk.charsets     erweiterte Zeichensaetze
RUN set -eu; \
    deps="$(jdeps --ignore-missing-deps --multi-release 25 --print-module-deps --recursive \
            --class-path '/extracted/lib/*' /extracted/app.jar)"; \
    echo "jdeps: $deps"; \
    jlink --add-modules "$deps,java.naming,java.management,jdk.unsupported,jdk.localedata,jdk.charsets" \
          --include-locales=de,fr,it,en \
          --strip-debug --no-man-pages --no-header-files \
          --output /jre

# --- Stage runtime ---
FROM alpine:3.24 AS runtime
ENV JAVA_HOME=/opt/java \
    PATH=/opt/java/bin:$PATH
RUN addgroup -S -g 10001 app \
 && adduser -S -D -H -u 10001 -G app -s /sbin/nologin app \
 && mkdir -p /data \
 && chown app:app /data
COPY --from=jre /jre /opt/java
# App-Dateien gehoeren root (nur lesbar fuer den App-User)
COPY --from=build /extracted /app
WORKDIR /app
USER 10001:10001
VOLUME /data
EXPOSE 8080
# Health nur auf dem internen Management-Port (nie publiziert)
HEALTHCHECK --interval=30s --timeout=5s --start-period=120s --retries=3 \
    CMD wget -q -O /dev/null http://127.0.0.1:8081/actuator/health || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-XX:+ExitOnOutOfMemoryError", "-jar", "/app/app.jar"]
