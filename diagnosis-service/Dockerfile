# syntax=docker/dockerfile:1
# ============================================================================
#  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
#  Module     : diagnosis-service
#  File       : Dockerfile
#  Author     : Shaamil
#  Created    : 2026-12-09
#  Purpose    : Multi-stage image: build diagnosis-service (and ims-common) with the
#               Maven Wrapper on a JDK, run the fat jar on a JRE as a non-root
#               user. Build context is the repository root.
#  Design ref : TRD Section 7.8 and 14
#  Traces to  : FR9, NFR9, S-2
# ============================================================================

# ---- build stage ------------------------------------------------------------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY . .
# Shared Maven cache across image builds; "locked" stops parallel builds clashing
RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    sh mvnw -B -q -pl diagnosis-service -am package -DskipTests

# ---- runtime stage ----------------------------------------------------------
FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 ims
WORKDIR /app
COPY --from=build /workspace/diagnosis-service/target/diagnosis-service.jar app.jar
USER ims
EXPOSE 8086
ENV JAVA_TOOL_OPTIONS="-Xmx256m"
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
