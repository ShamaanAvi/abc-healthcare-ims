# syntax=docker/dockerfile:1
# ============================================================================
#  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
#  Module     : imaging-service
#  File       : Dockerfile
#  Author     : Shaamil
#  Created    : 2026-12-09
#  Purpose    : Multi-stage image: build imaging-service (and ims-common) with
#               the Maven Wrapper on a JDK, run the fat jar on a JRE as a
#               non-root user. /data/images is created for that user so the
#               image storage volume is writable. Build context: repo root.
#  Design ref : TRD Section 7.6 and 14
#  Traces to  : FR5, NFR9, S-2
# ============================================================================

# ---- build stage ------------------------------------------------------------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY . .
# Shared Maven cache across image builds; "locked" stops parallel builds clashing
RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    sh mvnw -B -q -pl imaging-service -am package -DskipTests

# ---- runtime stage ----------------------------------------------------------
FROM eclipse-temurin:21-jre
# A named volume mounted on /data/images takes this owner on first use
RUN useradd --system --uid 10001 ims \
    && mkdir -p /data/images \
    && chown ims /data/images
WORKDIR /app
COPY --from=build /workspace/imaging-service/target/imaging-service.jar app.jar
USER ims
EXPOSE 8084
ENV JAVA_TOOL_OPTIONS="-Xmx256m"
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
