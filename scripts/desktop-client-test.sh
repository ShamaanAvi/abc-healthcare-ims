#!/usr/bin/env bash
# ============================================================================
#  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
#  Module     : scripts
#  File       : desktop-client-test.sh
#  Author     : Shaamil
#  Created    : 2026-12-11
#  Purpose    : Runs the JavaFX desktop client's tests headless (TestFX +
#               Monocle) in a Java 21 container, for machines without a JDK
#               or a display. LIVE=1 also runs DesktopLiveTest against the
#               running stack's gateway on the compose network and saves
#               screenshots under desktop-client/target/screenshots.
#  Design ref : Remediation R06 (option B), TRD 13a
#  Traces to  : FR14
# ============================================================================
#
# Usage (repository root):
#   ./scripts/desktop-client-test.sh            # unit and headless UI tests
#   LIVE=1 ./scripts/desktop-client-test.sh     # plus the full-stack test (stack running)
# With a local JDK 21 and a desktop, "./mvnw -pl desktop-client -am test" does the
# same; the container only adds the font libraries a slim JDK image lacks.
set -euo pipefail

LIVE="${LIVE:-0}"
NETWORK="${NETWORK:-ims_default}"
LIVE_API="${LIVE_API:-http://api-gateway:8080}"
REPO="$(pwd -W 2>/dev/null || pwd)"

# JavaFX text rendering on Linux needs Pango, FreeType, Fontconfig and a font.
PREPARE="apt-get update -qq >/dev/null && DEBIAN_FRONTEND=noninteractive apt-get install -y -qq \
  --no-install-recommends libpango-1.0-0 libpangoft2-1.0-0 libfontconfig1 libfreetype6 fonts-dejavu-core >/dev/null"

MAVEN="./mvnw -B -q -pl desktop-client -am test"
NETWORK_ARGS=()
if [ "$LIVE" = "1" ]; then
  MAVEN="$MAVEN -Dims.live.api=$LIVE_API"
  NETWORK_ARGS=(--network "$NETWORK")
fi

MSYS_NO_PATHCONV=1 docker run --rm "${NETWORK_ARGS[@]}" -v "$REPO:/work" -v ims-m2:/root/.m2 -w /work \
  eclipse-temurin:21-jdk bash -c "$PREPARE && $MAVEN"

echo "Test reports: desktop-client/target/surefire-reports"
[ "$LIVE" = "1" ] && echo "Screenshots: desktop-client/target/screenshots"
exit 0
