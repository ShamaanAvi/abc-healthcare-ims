# desktop-client (JavaFX)

Second graphical client of the IMS API, added in Phase 8R R06 (TRD Section 13a). It talks only to the API gateway, the same entry point as the web client and the CLI.

## Run

Needs a Java 21 runtime and a running stack (`docker compose up --build`).

```bash
./mvnw -pl desktop-client -am package -DskipTests
java -jar desktop-client/target/desktop-client.jar                       # http://localhost:8080
java -jar desktop-client/target/desktop-client.jar --api http://host:8080
```

The gateway address comes from `--api`, else the `IMS_API_URL` environment variable, else `http://localhost:8080`. Demo accounts are in `PRD.md` Section 9 (for example `admin`, `dana.doctor`, `paul.patient`).

The jar contains the JavaFX native libraries for Windows and Linux, plus those of the machine that built it (build it on a Mac to run it on that Mac).

## Screens

| Role | First screen | Can do |
|---|---|---|
| ADMIN | Patient search | Active patients and total cost, search, open any history |
| DOCTOR, RADIOLOGIST | Patient search | Search, open any history |
| PATIENT | Own history | Newest or oldest first; any other patient is refused by the server (403) |

A rejected, expired or revoked token returns to the login screen with "Your session has ended (...)".

## Tests

```bash
./scripts/desktop-client-test.sh             # headless, in a Java 21 container
LIVE=1 ./scripts/desktop-client-test.sh      # also against the running stack; screenshots in target/screenshots
```

With a local JDK: `./mvnw -pl desktop-client -am test`. On Linux, JavaFX needs Pango, FreeType and Fontconfig to draw text; without them the UI test classes are skipped with that reason.
