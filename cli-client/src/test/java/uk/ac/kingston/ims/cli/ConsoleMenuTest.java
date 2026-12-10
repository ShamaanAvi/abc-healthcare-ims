/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : ConsoleMenuTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Scripted CLI sessions against StubApi: the demo step 8 flow
 *               (login, list, count, total cost, history), add and delete
 *               patient, staff filter, login guard, unknown choices, error
 *               messages by status and clean exit at end of input.
 *  Design ref : TRD 13, PRD Section 10 step 8, TRD 15 (testing)
 *  Traces to  : FR14, FR1, FR2, FR3, FR4, FR11, FR12, FR13
 * ============================================================================
 */
package uk.ac.kingston.ims.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Scanner;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import uk.ac.kingston.ims.cli.commands.CliCommand;

class ConsoleMenuTest {

    private static final String PATIENT_PAGE = """
            {"content":[{"id":100000,"fullName":"Paul Patient","dateOfBirth":"1980-02-03","email":"paul@example.test",
              "status":"ACTIVE","conditions":["Asthma"]}],"page":0,"size":15,"totalElements":1,"totalPages":1}""";
    private static final String HISTORY = """
            {"patient":{"id":100000,"fullName":"Paul Patient","dateOfBirth":"1980-02-03","status":"ACTIVE"},
             "entries":[
               {"timestamp":"2026-12-01T09:00:00Z","type":"IMAGE_UPLOAD","description":"CT image uploaded","amount":36.00},
               {"timestamp":"2026-12-01T10:00:00Z","type":"REPORT","description":"Report drafted","amount":null}],
             "totalCost":252.00,"partial":true,"warnings":["Reports are unavailable"]}""";

    private StubApi stub;
    private ByteArrayOutputStream output;

    @BeforeEach
    void startStub() throws Exception {
        stub = new StubApi().on("POST", "/api/auth/login", 200, ApiClientTest.LOGIN_JSON);
        output = new ByteArrayOutputStream();
    }

    @AfterEach
    void stopStub() {
        stub.close();
    }

    private String run(String... lines) {
        String script = String.join("\n", lines) + "\n";
        ConsoleMenu menu = new ConsoleMenu(new ApiClient(stub.baseUri()), new Scanner(script),
                new PrintStream(output, true, StandardCharsets.UTF_8), (prompt, input) -> input.line(prompt));
        menu.run();
        return output.toString(StandardCharsets.UTF_8);
    }

    @Test
    void demoStepEightFlowShowsTheSameDataAsTheWebClient() {
        stub.on("GET", "/api/patients", 200, PATIENT_PAGE)
                .on("GET", "/api/patients/count", 200, "{\"activePatients\":7}")
                .on("GET", "/api/billing/summary", 200, "{\"totalCost\":504.0,\"patientsBilled\":2,\"chargeCount\":6}")
                .on("GET", "/api/patients/100000/history", 200, HISTORY);

        String text = run("1", "admin", "Admin123!", "2", "", "5", "6", "7", "100000", "", "0");

        assertThat(text).contains(ConsoleMenu.TITLE, "Logged in as admin (ADMIN).", "Logged in as admin (ADMIN)")
                .contains("100000  Paul Patient", "Page 1 of 1 (1 patients)")
                .contains("Active patients: 7")
                .contains("Total cost:      £504.00", "Charges:         6")
                .contains("Patient 100000: Paul Patient", "IMAGE_UPLOAD", "£36.00", "Total cost: £252.00")
                .contains("Some information is missing:", "  - Reports are unavailable")
                .endsWith("Goodbye." + System.lineSeparator());
        assertThat(stub.requests().stream().filter(request -> request.path().equals("/api/patients")).findFirst()
                .orElseThrow().query()).isEqualTo("page=0&size=15&sort=id%2Casc");
        assertThat(stub.last().query()).isEqualTo("order=asc");
    }

    @Test
    void aWrongPasswordSaysLoginFailed() {
        stub.on("POST", "/api/auth/login", 401,
                "{\"status\":401,\"error\":\"Unauthorized\",\"message\":\"Invalid username or password\"}");

        String text = run("1", "admin", "wrong", "0");

        assertThat(text).contains("Login failed: Invalid username or password.").doesNotContain("session expired");
    }

    @Test
    void commandsNeedALoginFirst() {
        String text = run("5", "0");

        assertThat(text).contains("Please log in first (option 1).");
        assertThat(stub.requests()).isEmpty();
    }

    @Test
    void aByteOrderMarkFromPipedInputIsIgnored() {
        stub.on("GET", "/api/patients/count", 200, "{\"activePatients\":3}");

        String text = run(ConsoleInput.BYTE_ORDER_MARK + "1", "admin", "pw", "", "5", "0");

        assertThat(text).contains("Logged in as admin (ADMIN).", "Active patients: 3").doesNotContain("Unknown option");
    }

    @Test
    void unknownChoicesAreReportedAndEndOfInputExits() {
        String text = run("9");

        assertThat(text).contains("Unknown option \"9\"").endsWith("Goodbye." + System.lineSeparator());
    }

    @Test
    void addPatientSendsTheDetailsAndShowsFieldErrors() {
        stub.on("POST", "/api/patients", 400, """
                {"status":400,"error":"Bad Request","message":"Validation failed",
                 "fieldErrors":{"address.postcode":"must not be blank"}}""");

        String text = run("1", "admin", "pw", "3", "Grace Hopper", "1 Navy Way", "London", "SW1 1AA", "UK",
                "not-a-date", "1906-12-09", "grace@example.test", "", "", "Asthma, , Hypertension", "grace", "Grace123!",
                "0");

        assertThat(text).contains("Please enter a date such as 1990-04-21.")
                .contains("Invalid input: Validation failed", "  - address.postcode: must not be blank");
        StubApi.Recorded request = stub.last();
        assertThat(request.path()).isEqualTo("/api/patients");
        assertThat(request.body()).contains("\"fullName\":\"Grace Hopper\"", "\"dateOfBirth\":\"1906-12-09\"",
                "\"conditions\":[\"Asthma\",\"Hypertension\"]", "\"username\":\"grace\"", "\"phone\":null");
    }

    @Test
    void addPatientReportsTheNewId() {
        stub.on("POST", "/api/patients", 201, "{\"id\":100014,\"fullName\":\"Grace Hopper\",\"status\":\"ACTIVE\"}");

        String text = run("1", "admin", "pw", "3", "Grace Hopper", "1 Navy Way", "London", "SW1 1AA", "UK",
                "1906-12-09", "grace@example.test", "", "", "", "grace", "Grace123!", "0");

        assertThat(text).contains("Registered patient 100014 with login grace.");
    }

    @Test
    void deletePatientAsksFirstAndCanBeCancelled() {
        stub.on("GET", "/api/patients/100002", 200, "{\"id\":100002,\"fullName\":\"Temp Demo\",\"status\":\"ACTIVE\"}")
                .on("DELETE", "/api/patients/100002", 204, null);

        String text = run("1", "admin", "pw", "4", "100002", "n", "4", "abc", "100002", "y", "0");

        assertThat(text).contains("Delete patient 100002 Temp Demo? (y/N)", "Cancelled.",
                "Please enter a whole number.", "Patient 100002 deleted (deactivated, login disabled).");
        assertThat(stub.requests().stream().filter(request -> request.method().equals("DELETE")).count()).isEqualTo(1);
    }

    @Test
    void errorsAreDescribedByStatus() {
        stub.on("GET", "/api/patients/999", 404,
                        "{\"status\":404,\"error\":\"Not Found\",\"message\":\"Patient 999 not found\"}")
                .on("GET", "/api/billing/summary", 503,
                        "{\"status\":503,\"error\":\"Service Unavailable\",\"message\":\"billing-service is not available\","
                                + "\"correlationId\":\"abc-123\"}");

        String text = run("1", "admin", "pw", "4", "999", "6", "0");

        assertThat(text).contains("Not found: Patient 999 not found")
                .contains("Error 503: billing-service is not available (correlation ID abc-123)");
    }

    @Test
    void aPatientsHistoryDefaultsToTheirOwnIdAndOtherIdsAreDenied() {
        stub.on("POST", "/api/auth/login", 200, """
                        {"token":"t","expiresAt":"2030-01-01T00:00:00Z","userId":5,"username":"paul",
                         "role":"PATIENT","personId":100000}""")
                .on("GET", "/api/patients/100000/history", 200, HISTORY)
                .on("GET", "/api/patients/100001/history", 403,
                        "{\"status\":403,\"error\":\"Forbidden\",\"message\":\"You may only access your own records\"}");

        String text = run("1", "paul", "pw", "7", "", "y", "7", "100001", "", "0");

        assertThat(text).contains("Patient ID [100000]", "Total cost: £252.00")
                .contains("Access denied: You may only access your own records");
        assertThat(stub.requests().get(1).query()).isEqualTo("order=desc");
    }

    @Test
    void staffListCanBeFilteredByType() {
        stub.on("GET", "/api/staff", 200, """
                {"content":[{"id":200001,"staffType":"RADIOLOGIST","fullName":"Rita Radiologist",
                  "registrationNumber":"GMC-2","department":"Radiology","canConfirmReports":false,"status":"ACTIVE"}],
                 "page":0,"size":50,"totalElements":1,"totalPages":1}""");

        String text = run("1", "admin", "pw", "8", "r", "0");

        assertThat(text).contains("200001  RADIOLOGIST  Rita Radiologist  GMC-2", "1 of 1 staff shown");
        assertThat(stub.last().query()).isEqualTo("type=RADIOLOGIST&page=0&size=50");
    }

    @Test
    void menuListsTheEightCommandsInTrdOrder() {
        ConsoleMenu menu = new ConsoleMenu(new ApiClient(stub.baseUri()), new Scanner(""),
                new PrintStream(output, true, StandardCharsets.UTF_8), (prompt, input) -> "");

        assertThat(menu.commands()).extracting(CliCommand::label).containsExactly("Login", "List patients",
                "Add patient", "Delete patient", "Count patients", "Total cost (billing summary)",
                "View patient history", "List staff");
        assertThat(menu.commandFor("3")).isSameAs(menu.commands().get(2));
        assertThat(menu.commandFor("x")).isNull();
        assertThat(menu.commands().getFirst().requiresLogin()).isFalse();
    }

    @Test
    void describeExplainsAnUnreachableApi() {
        String text = ConsoleMenu.describe(new ApiException(ApiException.NO_RESPONSE,
                "Cannot reach the API at http://localhost:8080 (ConnectException)", "cli-1", Map.of()));

        assertThat(text).contains("Is the system running (docker compose up)?").doesNotContain("cli-1");
    }
}
