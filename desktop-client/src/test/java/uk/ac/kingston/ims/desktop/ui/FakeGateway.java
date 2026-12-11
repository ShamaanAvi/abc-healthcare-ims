/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : desktop-client
 *  File       : FakeGateway.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : In-memory ImsGateway for the UI tests: two synthetic
 *               accounts (admin, patient 100000), one search result, one
 *               history, and switches that make the next calls fail with a
 *               chosen status.
 *  Design ref : TRD 13a
 *  Traces to  : FR4, FR11, FR12, FR13
 * ============================================================================
 */
package uk.ac.kingston.ims.desktop.ui;

import uk.ac.kingston.ims.desktop.api.GatewayException;
import uk.ac.kingston.ims.desktop.api.ImsGateway;
import uk.ac.kingston.ims.desktop.api.model.AdminTotals;
import uk.ac.kingston.ims.desktop.api.model.HistoryEntry;
import uk.ac.kingston.ims.desktop.api.model.PatientHistory;
import uk.ac.kingston.ims.desktop.api.model.PatientPage;
import uk.ac.kingston.ims.desktop.api.model.PatientSummary;
import uk.ac.kingston.ims.desktop.api.model.Session;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Test double for the gateway; synthetic data only. */
class FakeGateway implements ImsGateway {

    static final PatientSummary PAUL = new PatientSummary(100000L, "Paul Demo-Patient", LocalDate.of(1980, 4, 12), "ACTIVE");

    Session session;
    GatewayException nextHistoryFailure;
    GatewayException nextLoginFailure;
    boolean partialHistory;
    boolean lastNewestFirst;

    @Override
    public Session login(String username, String password) {
        if (nextLoginFailure != null) {
            throw nextLoginFailure;
        }
        Instant expiry = Instant.now().plusSeconds(3600);
        session = switch (username + "/" + password) {
            case "admin/Admin@123" -> new Session("admin-token", expiry, 1L, "admin", "ADMIN", null);
            case "paul.patient/Patient@123" -> new Session("paul-token", expiry, 4L, "paul.patient", "PATIENT", 100000L);
            case "dana.doctor/Doctor@123" -> new Session("dana-token", expiry, 2L, "dana.doctor", "DOCTOR", 500000L);
            default -> throw new GatewayException(401, "Invalid username or password", "test");
        };
        return session;
    }

    @Override
    public void logout() {
        session = null;
    }

    @Override
    public Optional<Session> session() {
        return Optional.ofNullable(session);
    }

    @Override
    public PatientPage searchPatients(String query, int page, int size) {
        requireStaff();
        List<PatientSummary> matches = query == null || query.isBlank() || PAUL.fullName().contains(query)
                ? List.of(PAUL) : List.of();
        return new PatientPage(matches, 0, size, matches.size(), 1);
    }

    @Override
    public PatientHistory history(long patientId, boolean newestFirst) {
        lastNewestFirst = newestFirst;
        if (nextHistoryFailure != null) {
            GatewayException failure = nextHistoryFailure;
            nextHistoryFailure = null;
            if (failure.status() == 401) {
                session = null; // as the real client does
            }
            throw failure;
        }
        List<HistoryEntry> entries = List.of(
                new HistoryEntry(Instant.parse("2026-12-01T09:00:00Z"), "IMAGE_UPLOAD", "XRAY image uploaded", new BigDecimal("20.00")),
                new HistoryEntry(Instant.parse("2026-12-01T11:00:00Z"), "IMAGE_REVIEW", "XRAY image reviewed", new BigDecimal("80.00")),
                new HistoryEntry(Instant.parse("2026-12-01T15:00:00Z"), "REPORT", "Diagnostic report 1 CONFIRMED", null));
        return new PatientHistory(PAUL, newestFirst ? entries.reversed() : entries, new BigDecimal("100.00"),
                partialHistory, partialHistory ? List.of("billing-service did not answer") : List.of());
    }

    @Override
    public AdminTotals adminTotals() {
        return new AdminTotals(23, new BigDecimal("4604.00"));
    }

    private void requireStaff() {
        if (session == null || "PATIENT".equals(session.role())) {
            throw new GatewayException(403, "You do not have permission to perform this action", "test");
        }
    }
}
