# syntax=docker/dockerfile:1.7

# ============================================================
# Stage 1 — Build
# ============================================================
FROM eclipse-temurin:25-jdk AS builder

WORKDIR /build

# Maven wrapper + configuración
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x ./mvnw

# pom.xml de cada módulo ANTES del código fuente.
# Mientras los poms no cambien, este layer (y la descarga de deps) se cachea.
COPY app/pom.xml          app/
COPY test-support/pom.xml test-support/
COPY shared/pom.xml       shared/
COPY customer/pom.xml     customer/
COPY provider/pom.xml     provider/
COPY catalog/pom.xml      catalog/
COPY sales/pom.xml        sales/
COPY purchasing/pom.xml   purchasing/

# Descarga dependencias y plugins offline.
RUN ./mvnw -B -ntp dependency:go-offline

# Código fuente completo en un solo COPY — evita errores cuando un módulo aún
# no tiene carpeta src/ (p.ej. sales, purchasing). .dockerignore se encarga
# de filtrar target/, .git/, .env, IDEs, docs, etc.
COPY . .

# Compila y empaqueta `app` con sus dependencias (-am), sin tests.
RUN ./mvnw -B -ntp -DskipTests -pl app -am package

# ============================================================
# Stage 2 — Runtime
# ============================================================
FROM eclipse-temurin:25-jre-alpine AS runtime

# Usuario no-root con UID/GID fijos (mejor para Kubernetes y para
# evitar ejecutar el JAR como root por defecto).
RUN addgroup -S -g 1001 app && \
    adduser  -S -u 1001 -G app app

WORKDIR /app

# Solo el fat JAR — ni el target/ entero, ni el .m2/ del builder.
COPY --from=builder --chown=app:app /build/app/target/erp-bridge-app-*.jar /app/app.jar

USER app

# Spring Boot lee server.port de application-dev.yml (8085).
EXPOSE 8085

# Variables de entorno esperadas (todas sobreescribibles con `docker run -e`):
#   SPRING_PROFILES_ACTIVE  — perfil Spring Boot (default: dev)
#   JAVA_OPTS               — flags JVM opcionales (p.ej. -XX:MaxRAMPercentage=75.0)
#   DB_HOST, DB_PORT, DB_NAME, DB_USER, DB_PASSWORD — datasource SQL Server
ENV SPRING_PROFILES_ACTIVE=dev \
    JAVA_OPTS=""

# `sh -c` permite expandir env vars en runtime; `exec` propaga SIGTERM a la JVM
# para que Spring Boot cierre limpiamente (graceful shutdown).
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -Dspring.profiles.active=$SPRING_PROFILES_ACTIVE -jar /app/app.jar"]