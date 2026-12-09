/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : audit-service (tests)
 *  File       : AuditRecordTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests for AuditRecord.from: fields are copied, an
 *               unknown action or a missing required field is rejected.
 *  Design ref : TRD 7.10, TRD 15
 *  Traces to  : FR15
 * ============================================================================
 */
package uk.ac.kingston.ims.audit.domain;

import org.junit.jupiter.api.Test;
import uk.ac.kingston.ims.common.events.AuditAction;
import uk.ac.kingston.ims.common.events.AuditEvent;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuditRecordTest {

    private static final Instant OCCURRED = Instant.parse("2026-12-08T09:00:00Z");
    private static final Instant RECEIVED = Instant.parse("2026-12-08T09:00:01Z");

    private static AuditEvent event(String action, String sourceService) {
        return new AuditEvent(UUID.randomUUID(), OCCURRED, 10L, "PATIENT", action, "Patient", "100001",
                100001L, sourceService, AuditEvent.OUTCOME_DENIED);
    }

    @Test
    void copiesEveryField() {
        AuditEvent event = event("DENIED", "patient-service");

        AuditRecord record = AuditRecord.from(event, RECEIVED);

        assertThat(record.getId()).isNull();
        assertThat(record.getEventId()).isEqualTo(event.eventId());
        assertThat(record.getOccurredAt()).isEqualTo(OCCURRED);
        assertThat(record.getReceivedAt()).isEqualTo(RECEIVED);
        assertThat(record.getActorId()).isEqualTo(10L);
        assertThat(record.getActorRole()).isEqualTo("PATIENT");
        assertThat(record.getAction()).isEqualTo(AuditAction.DENIED);
        assertThat(record.getResourceType()).isEqualTo("Patient");
        assertThat(record.getResourceId()).isEqualTo("100001");
        assertThat(record.getPatientId()).isEqualTo(100001L);
        assertThat(record.getSourceService()).isEqualTo("patient-service");
        assertThat(record.getOutcome()).isEqualTo("DENIED");
    }

    @Test
    void rejectsUnknownActionAndMissingFields() {
        assertThatThrownBy(() -> AuditRecord.from(event("PEEK", "patient-service"), RECEIVED))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AuditRecord.from(event("READ", null), RECEIVED))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("sourceService");
    }
}
