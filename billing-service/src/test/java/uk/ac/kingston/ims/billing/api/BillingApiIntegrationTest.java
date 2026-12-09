/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service (tests)
 *  File       : BillingApiIntegrationTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Full-stack tests on H2: the CT flow's three task events give
 *               a total of 252.00, a redelivered event is not charged twice,
 *               unpriceable events are rejected, and the endpoints enforce
 *               their roles and patient ownership.
 *  Design ref : TRD 7.9, TRD 15
 *  Traces to  : FR4, FR10, FR11, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.api;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import uk.ac.kingston.ims.billing.messaging.TaskRecordedListener;
import uk.ac.kingston.ims.billing.support.TestTokens;
import uk.ac.kingston.ims.common.audit.AuditPublisher;
import uk.ac.kingston.ims.common.events.TaskRecordedEvent;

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
class BillingApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TaskRecordedListener listener;

    @MockitoBean
    private AuditPublisher auditPublisher;

    private static TaskRecordedEvent task(long taskId, long patientId, String taskType, String modality) {
        return new TaskRecordedEvent(UUID.randomUUID(), Instant.parse("2026-12-07T10:00:00Z"), taskId, patientId,
                modality == null ? null : UUID.randomUUID(), taskType, modality, 500001L);
    }

    @Test
    void ctFlowTotalsTwoHundredFiftyTwoAndDuplicatesAreIgnored() throws Exception {
        long patientId = 100301L;
        TaskRecordedEvent upload = task(9001, patientId, "IMAGE_UPLOAD", "CT");
        listener.onTaskRecorded(upload);
        listener.onTaskRecorded(task(9002, patientId, "IMAGE_REVIEW", "CT"));
        listener.onTaskRecorded(task(9003, patientId, "REPORT_CONFIRMATION", "CT"));
        listener.onTaskRecorded(upload); // redelivery: same taskId

        mockMvc.perform(get("/api/billing/patients/{id}", patientId)
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.patientId").value(patientId))
                .andExpect(jsonPath("$.charges", hasSize(3)))
                .andExpect(jsonPath("$.charges[0].amount").value(36.00))
                .andExpect(jsonPath("$.totalCost").value(252.00));
    }

    @Test
    void seedGivesPaulFiveChargesTotalling320() throws Exception {
        mockMvc.perform(get("/api/billing/patients/{id}", 100000L)
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.patient(100000L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.charges", hasSize(5)))
                .andExpect(jsonPath("$.charges[3].modality").value("CT"))
                .andExpect(jsonPath("$.charges[3].amount").value(36.00))
                .andExpect(jsonPath("$.totalCost").value(320.00));
    }

    @Test
    void consultationIsSixtyPounds() throws Exception {
        long patientId = 100302L;
        listener.onTaskRecorded(task(9101, patientId, "CONSULTATION", null));

        mockMvc.perform(get("/api/billing/patients/{id}", patientId)
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.patient(patientId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.charges[0].modality").doesNotExist())
                .andExpect(jsonPath("$.totalCost").value(60.00));
    }

    @Test
    void unpriceableEventIsRejectedNotRetriedForever() {
        assertThatThrownBy(() -> listener.onTaskRecorded(task(9201, 100303L, "IMAGE_REVIEW", null)))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        assertThatThrownBy(() -> listener.onTaskRecorded(task(9202, 100303L, "TELEPATHY", "CT")))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }

    @Test
    void unknownPatientHasEmptyAccount() throws Exception {
        mockMvc.perform(get("/api/billing/patients/{id}", 100399L)
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.charges", hasSize(0)))
                .andExpect(jsonPath("$.totalCost").value(0.00));
    }

    @Test
    void accessRulesAreEnforced() throws Exception {
        mockMvc.perform(get("/api/billing/patients/100000"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/billing/patients/100000")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.radiologist()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/billing/patients/100001")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.patient(100000L)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        mockMvc.perform(get("/api/billing/summary").header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(status().isForbidden());
    }

    @Test
    void summaryAndTariff() throws Exception {
        mockMvc.perform(get("/api/billing/summary").header(HttpHeaders.AUTHORIZATION, TestTokens.admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCost").exists())
                .andExpect(jsonPath("$.chargeCount").exists());
        mockMvc.perform(get("/api/billing/tariff").header(HttpHeaders.AUTHORIZATION, TestTokens.patient(100000L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[1].taskType").value("IMAGE_REVIEW"))
                .andExpect(jsonPath("$[1].priceByModality.MRI").value(200.00))
                .andExpect(jsonPath("$[3].baseCost").value(60.00));
    }
}
