/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : audit-service (tests)
 *  File       : AuditApiIntegrationTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Full-stack tests on H2: events handed to the listener are
 *               stored once (redelivery ignored), malformed events go to the
 *               DLQ, and GET /api/audit filters by patient, action and date,
 *               lists newest first and is ADMIN only.
 *  Design ref : TRD 7.10, TRD 15
 *  Traces to  : FR15, NFR2, NFR4
 * ============================================================================
 */
package uk.ac.kingston.ims.audit.api;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import uk.ac.kingston.ims.audit.messaging.AuditEventListener;
import uk.ac.kingston.ims.audit.support.TestTokens;
import uk.ac.kingston.ims.common.audit.AuditPublisher;
import uk.ac.kingston.ims.common.events.AuditEvent;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AuditApiIntegrationTest {

    /** Patient used only by this test class, so seed-free filters are exact. */
    private static final long PATIENT = 100901L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuditEventListener listener;

    @MockitoBean
    private AuditPublisher auditPublisher;

    private static AuditEvent event(String occurredAt, String action, String outcome, Long patientId) {
        return new AuditEvent(UUID.randomUUID(), Instant.parse(occurredAt), 2L, "DOCTOR", action, "Patient",
                patientId == null ? null : patientId.toString(), patientId, "patient-service", outcome);
    }

    @BeforeAll
    void storeEvents() {
        AuditEvent read = event("2026-12-01T09:00:00Z", "READ", AuditEvent.OUTCOME_SUCCESS, PATIENT);
        listener.onAuditEvent(read);
        listener.onAuditEvent(event("2026-12-02T09:00:00Z", "UPDATE", AuditEvent.OUTCOME_SUCCESS, PATIENT));
        listener.onAuditEvent(event("2026-12-03T09:00:00Z", "DENIED", AuditEvent.OUTCOME_DENIED, PATIENT));
        listener.onAuditEvent(event("2026-12-03T10:00:00Z", "LOGIN", AuditEvent.OUTCOME_SUCCESS, null));
        listener.onAuditEvent(read); // redelivery: same eventId, stored once
    }

    @Test
    void patientFilter_listsNewestFirst_andRedeliveryIsStoredOnce() throws Exception {
        mockMvc.perform(get("/api/audit").param("patientId", Long.toString(PATIENT))
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content", hasSize(3)))
                .andExpect(jsonPath("$.content[0].action").value("DENIED"))
                .andExpect(jsonPath("$.content[0].outcome").value("DENIED"))
                .andExpect(jsonPath("$.content[1].action").value("UPDATE"))
                .andExpect(jsonPath("$.content[2].action").value("READ"))
                .andExpect(jsonPath("$.content[2].sourceService").value("patient-service"));
    }

    @Test
    void actionAndDateFilters_combine_andToIsInclusive() throws Exception {
        mockMvc.perform(get("/api/audit").param("action", "DENIED").param("patientId", Long.toString(PATIENT))
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].resourceId").value("100901"));

        mockMvc.perform(get("/api/audit").param("from", "2026-12-02").param("to", "2026-12-03")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].action").value("LOGIN"));
    }

    @Test
    void badFilters_are400() throws Exception {
        mockMvc.perform(get("/api/audit").param("action", "PEEK")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        mockMvc.perform(get("/api/audit").param("from", "2026-12-03").param("to", "2026-12-01")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.admin()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void onlyAdmin_canSearch() throws Exception {
        mockMvc.perform(get("/api/audit")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/audit").header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/audit").header(HttpHeaders.AUTHORIZATION, TestTokens.patient(PATIENT)))
                .andExpect(status().isForbidden());
    }

    @Test
    void malformedEvent_isRejectedWithoutRequeue() {
        assertThatThrownBy(() -> listener.onAuditEvent(
                event("2026-12-04T09:00:00Z", "PEEK", AuditEvent.OUTCOME_SUCCESS, PATIENT)))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        assertThatThrownBy(() -> listener.onAuditEvent(new AuditEvent(UUID.randomUUID(), null, null, null,
                "READ", "Patient", null, null, "patient-service", AuditEvent.OUTCOME_SUCCESS)))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }
}
