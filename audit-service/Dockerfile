# syntax=docker/dockerfile:1
# ============================================================================
#  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
#  Module     : audit-service
#  File       : Dockerfile
#  Author     : Shaamil
#  Created    : 2026-12-09
#  Purpose    : Multi-stage image. The build stage (identical in every service
#               Dockerfile) builds all server modules in one Maven reactor;
#               the runtime stage runs audit-service.jar on a JRE as a
#               non-root user. Build context is the repository root.
#  Design ref : TRD Section 7.10 and 14
#  Traces to  : FR15, NFR9, S-2
# ============================================================================

# ---- build stage ------------------------------------------------------------
# Keep this stage byte-identical in all ten service Dockerfiles. BuildKit runs
# identical steps only once, so a single reactor build of every server module
# feeds all ten images (Phase 8R R01). Before, each image ran its own build
# and recompiled ims-common, one after another behind the Maven cache lock.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY . .
# Shared Maven cache across image builds; "locked" stops concurrent builds clashing
RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    sh mvnw -B -q -T 1C package -DskipTests -pl '!cli-client,!desktop-client'

# ---- runtime stage ----------------------------------------------------------
FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 ims
WORKDIR /app
COPY --from=build /workspace/audit-service/target/audit-service.jar app.jar
USER ims
EXPOSE 8088
ENV JAVA_TOOL_OPTIONS="-Xmx256m"
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
