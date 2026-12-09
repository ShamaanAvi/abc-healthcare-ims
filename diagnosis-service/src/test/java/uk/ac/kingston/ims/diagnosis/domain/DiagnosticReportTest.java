/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : diagnosis-service (tests)
 *  File       : DiagnosticReportTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests of the report state rules on the entity itself:
 *               DRAFT to CONFIRMED once, a confirmed report is final.
 *  Design ref : CWK1 Fig. 3 (DiagnosticReport.confirm), TRD 7.8, TRD 15
 *  Traces to  : FR8, FR9
 * ============================================================================
 */
package uk.ac.kingston.ims.diagnosis.domain;

import org.junit.jupiter.api.Test;
import uk.ac.kingston.ims.common.error.ConflictException;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DiagnosticReportTest {

    private static DiagnosticReport newDraft() {
        return DiagnosticReport.draft(100000L, UUID.randomUUID(), "CT", 500001L, "Synthetic findings",
                "Synthetic diagnosis", Instant.parse("2026-12-02T13:00:00Z"));
    }

    @Test
    void newReportIsDraft() {
        DiagnosticReport report = newDraft();

        assertThat(report.getStatus()).isEqualTo(ReportStatus.DRAFT);
        assertThat(report.isConfirmed()).isFalse();
        assertThat(report.getConfirmedBy()).isNull();
        assertThat(report.getUpdatedAt()).isEqualTo(report.getCreatedAt());
    }

    @Test
    void confirmRecordsDoctorAndTime() {
        DiagnosticReport report = newDraft();
        Instant confirmedAt = Instant.parse("2026-12-02T15:00:00Z");

        report.confirm(500000L, confirmedAt);

        assertThat(report.getStatus()).isEqualTo(ReportStatus.CONFIRMED);
        assertThat(report.getConfirmedBy()).isEqualTo(500000L);
        assertThat(report.getConfirmedAt()).isEqualTo(confirmedAt);
        assertThat(report.getUpdatedAt()).isEqualTo(confirmedAt);
    }

    @Test
    void secondConfirmationIsConflict() {
        DiagnosticReport report = newDraft();
        report.confirm(500000L);

        assertThatThrownBy(() -> report.confirm(500002L))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Report already confirmed");
        assertThat(report.getConfirmedBy()).isEqualTo(500000L); // first confirmation stands
    }

    @Test
    void draftCanBeRevised() {
        DiagnosticReport report = newDraft();

        report.revise("Revised findings", "Revised diagnosis");

        assertThat(report.getFindings()).isEqualTo("Revised findings");
        assertThat(report.getDiagnosis()).isEqualTo("Revised diagnosis");
        assertThat(report.getStatus()).isEqualTo(ReportStatus.DRAFT);
    }

    @Test
    void confirmedReportCannotBeRevised() {
        DiagnosticReport report = newDraft();
        report.confirm(500000L);

        assertThatThrownBy(() -> report.revise("x", "y")).isInstanceOf(ConflictException.class);
        assertThat(report.getFindings()).isEqualTo("Synthetic findings");
    }
}
