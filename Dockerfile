# syntax=docker/dockerfile:1

# ---------------------------------------------------------------------------
# Parametros de trazabilidad
# ---------------------------------------------------------------------------
ARG APP_NAME=app
ARG APP_VERSION=0.0.0-dev
ARG APP_REVISION=unknown
ARG APP_CREATED=1970-01-01T00:00:00Z
ARG APP_TITLE="${APP_NAME}"
ARG APP_DESCRIPTION="Aplicacion contenedorizada — build endurecido multi-etapa"
ARG APP_LICENSE="AGPL-3.0-or-later"
ARG APP_SOURCE=""
ARG APP_URL=""

LABEL org.opencontainers.image.title="${APP_TITLE}" \
      org.opencontainers.image.description="${APP_DESCRIPTION}" \
      org.opencontainers.image.version="${APP_VERSION}" \
      org.opencontainers.image.revision="${APP_REVISION}" \
      org.opencontainers.image.created="${APP_CREATED}" \
      org.opencontainers.image.licenses="${APP_LICENSE}" \
      org.opencontainers.image.source="${APP_SOURCE}" \
      org.opencontainers.image.url="${APP_URL}"

# ===========================================================================
# STAGE 1 — build.
# ===========================================================================
FROM eclipse-temurin:17-jdk AS build
WORKDIR /build

COPY backend/pom.xml ./pom.xml
COPY backend/checkstyle.xml ./checkstyle.xml
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -ntp dependency:go-offline

COPY backend/src ./src
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -ntp clean package -DskipTests

# ===========================================================================
# STAGE 2 — final.
# ===========================================================================
FROM gcr.io/distroless/java17-debian12:nonroot

ARG APP_NAME
ARG APP_VERSION
ARG APP_REVISION
ARG APP_CREATED
ARG APP_TITLE
ARG APP_DESCRIPTION
ARG APP_LICENSE
ARG APP_SOURCE
ARG APP_URL
LABEL org.opencontainers.image.title="${APP_TITLE}" \
      org.opencontainers.image.description="${APP_DESCRIPTION}" \
      org.opencontainers.image.version="${APP_VERSION}" \
      org.opencontainers.image.revision="${APP_REVISION}" \
      org.opencontainers.image.created="${APP_CREATED}" \
      org.opencontainers.image.licenses="${APP_LICENSE}" \
      org.opencontainers.image.source="${APP_SOURCE}" \
      org.opencontainers.image.url="${APP_URL}"

WORKDIR /app
COPY --from=build --chown=65532:65532 /build/target/*.jar /app/app.jar

RUN echo "{\"name\":\"${APP_NAME}\",\"version\":\"${APP_VERSION}\",\"revision\":\"${APP_REVISION}\",\"created\":\"${APP_CREATED}\"}" > /app/version.json

USER 65532:65532

EXPOSE 8080

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]