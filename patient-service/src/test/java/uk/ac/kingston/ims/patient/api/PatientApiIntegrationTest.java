/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service (tests)
 *  File       : PatientApiIntegrationTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : End-to-end test of /api/patients on H2 with signed test tokens: seed IDs, roles (401/403), create, search, count, soft delete and ownership denial. auth-service and RabbitMQ are mocked.
 *  Design ref : TRD 7.4, 15
 *  Traces to  : FR1, FR2, FR4, FR11, FR13
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.ResourceAccessException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import uk.ac.kingston.ims.common.audit.AuditPublisher;
import uk.ac.kingston.ims.common.events.AuditEvent;
import uk.ac.kingston.ims.patient.client.AuthClient;
import uk.ac.kingston.ims.patient.client.BillingAccountResponse;
import uk.ac.kingston.ims.patient.client.BillingClient;
import uk.ac.kingston.ims.patient.client.DiagnosisClient;
import uk.ac.kingston.ims.patient.client.WorkflowClient;
import uk.ac.kingston.ims.patient.client.WorkflowTaskResponse;
import uk.ac.kingston.ims.patient.support.TestTokens;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PatientApiIntegrationTest {

    private static final String NEW_PATIENT = """
            {"fullName":"Integration Patient","address":{"line1":"9 Test St","city":"Kingston",
             "postcode":"KT1 9ZZ","country":"UK"},"dateOfBirth":"1999-05-05","email":"it@example.test",
             "conditions":["Asthma"],"username":"it.patient","password":"Secret@123"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthClient authClient;

    @MockitoBean
    private AuditPublisher auditPublisher;

    @MockitoBean
    private WorkflowClient workflowClient;

    @MockitoBean
    private DiagnosisClient diagnosisClient;

    @MockitoBean
    private BillingClient billingClient;

    @Test
    void seed_patientCanReadOwnRecord() throws Exception {
        mockMvc.perform(get("/api/patients/100000").header(HttpHeaders.AUTHORIZATION, TestTokens.patient(100000L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(100000))
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void patientReadingAnotherPatient_returns403AndPublishesDenied() throws Exception {
        mockMvc.perform(get("/api/patients/100001").header(HttpHeaders.AUTHORIZATION, TestTokens.patient(100000L)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        verify(auditPublisher).publish(argThat(event -> AuditEvent.OUTCOME_DENIED.equals(event.outcome())
                && Long.valueOf(100001L).equals(event.patientId())));
    }

    @Test
    void noToken_returns401() throws Exception {
        mockMvc.perform(get("/api/patients")).andExpect(status().isUnauthorized());
    }

    @Test
    void patientListingPatients_returns403() throws Exception {
        mockMvc.perform(get("/api/patients").header(HttpHeaders.AUTHORIZATION, TestTokens.patient(100000L)))
                .andExpect(status().isForbidden());
    }

    @Test
    void doctorCreatingPatient_returns403() throws Exception {
        mockMvc.perform(post("/api/patients").header(HttpHeaders.AUTHORIZATION, TestTokens.doctor())
                        .contentType(MediaType.APPLICATION_JSON).content(NEW_PATIENT))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_invalidBody_returns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/patients").header(HttpHeaders.AUTHORIZATION, TestTokens.admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.fullName").value("fullName is required"));
    }

    @Test
    void search_badSortField_returns400() throws Exception {
        mockMvc.perform(get("/api/patients?sort=password").header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void search_sortFieldAndDirection_followsTrdFormat() throws Exception {
        mockMvc.perform(get("/api/patients?sort=id,asc").header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(100000));
        mockMvc.perform(get("/api/patients?sort=id,sideways").header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void search_byNameFragment_findsSeedPatient() throws Exception {
        mockMvc.perform(get("/api/patients?q=priya").header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(100001))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void createThenDelete_changesActiveCount() throws Exception {
        String admin = TestTokens.admin();
        int before = JsonPath.read(mockMvc.perform(get("/api/patients/count").header(HttpHeaders.AUTHORIZATION, admin))
                .andReturn().getResponse().getContentAsString(), "$.activePatients");

        String body = mockMvc.perform(post("/api/patients").header(HttpHeaders.AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON).content(NEW_PATIENT))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andReturn().getResponse().getContentAsString();
        int newId = JsonPath.read(body, "$.id");
        verify(authClient).createUser(argThat(request -> request.personId() == newId));

        mockMvc.perform(get("/api/patients/count").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(jsonPath("$.activePatients").value(before + 1));

        mockMvc.perform(delete("/api/patients/" + newId).header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isNoContent());
        verify(authClient).disableUser(newId);

        mockMvc.perform(get("/api/patients/count").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(jsonPath("$.activePatients").value(before));
        mockMvc.perform(get("/api/patients/" + newId).header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/patients/" + newId + "/exists").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(jsonPath("$.exists").value(true))
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void history_paulSeesOwnDateOrderedHistoryWithTotal_andPartialWhenBillingIsDown() throws Exception {
        UUID ctImage = UUID.fromString("00000000-0000-4000-8000-000000000102");
        when(workflowClient.getTasks(100000L, "asc")).thenReturn(List.of(
                new WorkflowTaskResponse(4L, ctImage, null, "IMAGE_UPLOAD", "CT", Instant.parse("2026-12-02T10:30:00Z")),
                new WorkflowTaskResponse(5L, ctImage, 2L, "IMAGE_REVIEW", "CT", Instant.parse("2026-12-02T13:00:00Z"))));
        when(diagnosisClient.getReports(100000L)).thenReturn(List.of());
        when(billingClient.getAccount(100000L)).thenReturn(new BillingAccountResponse(100000L, List.of(
                new BillingAccountResponse.Charge(4L, 4L, "IMAGE_UPLOAD", "CT", new BigDecimal("36.00"),
                        Instant.parse("2026-12-02T10:30:00Z")),
                new BillingAccountResponse.Charge(5L, 5L, "IMAGE_REVIEW", "CT", new BigDecimal("144.00"),
                        Instant.parse("2026-12-02T13:00:00Z"))), new BigDecimal("180.00")));
        String paul = TestTokens.patient(100000L);

        mockMvc.perform(get("/api/patients/100000/history").header(HttpHeaders.AUTHORIZATION, paul))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.patient.id").value(100000))
                .andExpect(jsonPath("$.patient.address").doesNotExist())
                .andExpect(jsonPath("$.entries[0].type").value("IMAGE_REVIEW"))   // newest first
                .andExpect(jsonPath("$.entries[0].amount").value(144.00))
                .andExpect(jsonPath("$.entries[1].type").value("IMAGE_UPLOAD"))
                .andExpect(jsonPath("$.totalCost").value(180.00))
                .andExpect(jsonPath("$.partial").value(false));

        when(billingClient.getAccount(100000L)).thenThrow(new ResourceAccessException("billing down"));
        mockMvc.perform(get("/api/patients/100000/history").param("order", "asc")
                        .header(HttpHeaders.AUTHORIZATION, paul))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries[0].type").value("IMAGE_UPLOAD"))
                .andExpect(jsonPath("$.partial").value(true))
                .andExpect(jsonPath("$.warnings[0]").value(org.hamcrest.Matchers.containsString("billing-service")))
                .andExpect(jsonPath("$.totalCost").doesNotExist());
    }

    @Test
    void history_otherPatient_is403_andBadOrder_is400() throws Exception {
        mockMvc.perform(get("/api/patients/100001/history")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.patient(100000L)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/patients/100000/history").param("order", "sideways")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/patients/100000/history"))
                .andExpect(status().isUnauthorized());
    }
}
