/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : workflow-service (tests)
 *  File       : WorkflowApiIntegrationTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Full-stack tests on H2: events delivered twice create one
 *               task (unique sourceEventId), the timeline endpoint orders
 *               and protects tasks, and consultations obey their roles.
 *  Design ref : TRD 7.7, TRD 15
 *  Traces to  : FR4, FR7, FR12, FR16, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.workflow.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import uk.ac.kingston.ims.common.audit.AuditPublisher;
import uk.ac.kingston.ims.common.events.ImageUploadedEvent;
import uk.ac.kingston.ims.common.events.ReportDraftedEvent;
import uk.ac.kingston.ims.common.events.TaskRecordedEvent;
import uk.ac.kingston.ims.workflow.client.PatientClient;
import uk.ac.kingston.ims.workflow.client.PatientExistsResponse;
import uk.ac.kingston.ims.workflow.messaging.TaskEventPublisher;
import uk.ac.kingston.ims.workflow.messaging.WorkflowEventListener;
import uk.ac.kingston.ims.workflow.support.TestTokens;

import java.time.Instant;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WorkflowApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private WorkflowEventListener listener;

    @MockitoBean
    private PatientClient patientClient;

    @MockitoBean
    private TaskEventPublisher eventPublisher;

    @MockitoBean
    private AuditPublisher auditPublisher;

    @BeforeEach
    void patientsAreActive() {
        when(patientClient.exists(anyLong())).thenReturn(new PatientExistsResponse(true, true));
    }

    @Test
    void sameEventDeliveredTwiceCreatesOneTask() throws Exception {
        long patientId = 100101L;
        ImageUploadedEvent event = new ImageUploadedEvent(UUID.randomUUID(), Instant.parse("2026-12-05T09:00:00Z"),
                UUID.randomUUID(), patientId, "MRI", "BRAIN_CANCER", 500001L);

        listener.onImageUploaded(event);
        listener.onImageUploaded(event); // redelivery

        mockMvc.perform(get("/api/workflow/tasks").param("patientId", String.valueOf(patientId))
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].taskType").value("IMAGE_UPLOAD"))
                .andExpect(jsonPath("$[0].modality").value("MRI"));
        verify(eventPublisher, atLeastOnce()).publishTaskRecorded(any(TaskRecordedEvent.class));
    }

    @Test
    void timelineIsOrderedAndPatientSeesOnlyOwn() throws Exception {
        long patientId = 100102L;
        UUID imageId = UUID.randomUUID();
        listener.onReportDrafted(new ReportDraftedEvent(UUID.randomUUID(), Instant.parse("2026-12-06T11:00:00Z"),
                3L, imageId, patientId, "XRAY", 500001L));
        listener.onImageUploaded(new ImageUploadedEvent(UUID.randomUUID(), Instant.parse("2026-12-06T09:00:00Z"),
                imageId, patientId, "XRAY", "FRACTURE", 500001L));

        mockMvc.perform(get("/api/workflow/tasks").param("patientId", String.valueOf(patientId))
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.radiologist()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].taskType").value("IMAGE_REVIEW"))   // newest first by default
                .andExpect(jsonPath("$[1].taskType").value("IMAGE_UPLOAD"));

        mockMvc.perform(get("/api/workflow/tasks").param("order", "asc")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.patient(patientId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].taskType").value("IMAGE_UPLOAD"))
                .andExpect(jsonPath("$[1].reportId").value(3));

        mockMvc.perform(get("/api/workflow/tasks").param("patientId", "100103")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.patient(patientId)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void seedGivesPaulFiveTasksInTimeOrder() throws Exception {
        mockMvc.perform(get("/api/workflow/tasks").param("order", "asc")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.patient(100000L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[0].taskType").value("IMAGE_UPLOAD"))
                .andExpect(jsonPath("$[0].modality").value("XRAY"))
                .andExpect(jsonPath("$[2].taskType").value("REPORT_CONFIRMATION"))
                .andExpect(jsonPath("$[2].reportId").value(1))
                .andExpect(jsonPath("$[4].taskType").value("IMAGE_REVIEW"))
                .andExpect(jsonPath("$[4].imageId").value("00000000-0000-4000-8000-000000000102"));
    }

    @Test
    void badOrderIsRejected() throws Exception {
        mockMvc.perform(get("/api/workflow/tasks").param("patientId", "100000").param("order", "sideways")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void doctorRecordsConsultation() throws Exception {
        mockMvc.perform(post("/api/workflow/tasks").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":100104,\"notes\":\"Discussed results\"}")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.taskType").value("CONSULTATION"))
                .andExpect(jsonPath("$.performedBy").value(500000));
        verify(eventPublisher).publishTaskRecorded(any(TaskRecordedEvent.class));
    }

    @Test
    void onlyConsultationsCanBeRecordedByHand() throws Exception {
        mockMvc.perform(post("/api/workflow/tasks").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":100104,\"taskType\":\"IMAGE_REVIEW\"}")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.admin()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void consultationRolesAreEnforced() throws Exception {
        String body = "{\"patientId\":100104}";
        mockMvc.perform(post("/api/workflow/tasks").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/workflow/tasks").contentType(MediaType.APPLICATION_JSON).content(body)
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.radiologist()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/workflow/tasks/1")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.patient(100000L)))
                .andExpect(status().isForbidden());
    }
}
