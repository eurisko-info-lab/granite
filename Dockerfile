# syntax=docker/dockerfile:1

# --- Builder ------------------------------------------------------------
# sbt is installed from the official release tarball, pinned to the exact
# version in project/build.properties, rather than trusting a third-party
# sbt base image's version.
FROM eclipse-temurin:21-jdk AS builder

ARG SBT_VERSION=1.10.7
RUN curl -fL "https://github.com/sbt/sbt/releases/download/v${SBT_VERSION}/sbt-${SBT_VERSION}.tgz" \
    | tar xz -C /usr/local
ENV PATH="/usr/local/sbt/bin:${PATH}"

WORKDIR /build
COPY . .
RUN sbt studioFrontend/fullLinkJS studioBackend/assembly

# --- Runtime --------------------------------------------------------------
FROM eclipse-temurin:21-jre AS runtime
WORKDIR /app

COPY --from=builder /build/studio/backend/target/scala-3.3.4/granite-studio-backend-assembly-*.jar /app/app.jar
COPY --from=builder /build/studio/frontend/target/scala-3.3.4/granite-studio-frontend-opt/main.js \
    /app/studio/frontend/target/scala-3.3.4/granite-studio-frontend-opt/main.js

ENV GRANITE_STUDIO_PORT=8088
ENV GRANITE_STUDIO_DATA_DIR=/app/data
VOLUME ["/app/data"]
EXPOSE 8088

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
