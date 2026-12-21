# syntax=docker/dockerfile:1.7

# The build stage runs on the host platform ($BUILDPLATFORM) and produces a
# platform-independent JAR. The runtime stage runs on the target platform.
FROM --platform=$BUILDPLATFORM maven:3.10.2-eclipse-temurin-27 AS builder
WORKDIR /src
COPY pom.xml maven-settings.xml ./
COPY src ./src
# Cache mount do repositório Maven local (mais rápido em rebuilds locais) e
# settings com o mirror do Maven Central (AGENTS.md §7.6: HTTP 429 em CI).
RUN --mount=type=cache,id=maven-repository,target=/root/.m2/repository,sharing=locked \
  mvn -B -ntp -q -s ./maven-settings.xml package -DskipTests

FROM eclipse-temurin:21-jre-alpine
# Pick up patched Alpine packages (busybox/openssl/sqlite) available in the
# repositories. Without this, the base tag may ship HIGH CVEs.
#
# UID 65532 (the distroless "nonroot" UID) is intentional: k3s on Android
# denies socket() to UIDs in the 10000-19999 app range, which makes Tomcat
# fail with "SocketException: Operation not permitted". Keep the runtime user
# outside that range.
RUN apk upgrade --no-cache \
  && addgroup -S -g 65532 spring \
  && adduser -S -D -H -u 65532 -G spring spring
WORKDIR /app
COPY --from=builder --chown=65532:65532 /src/target/*.jar /app/app.jar
USER 65532:65532
ENV JAVA_OPTS="-XX:MaxRAMPercentage=45 -XX:MaxMetaspaceSize=96m -XX:+UseSerialGC -Xss512k -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
