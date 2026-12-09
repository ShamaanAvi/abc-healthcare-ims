/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : staff-service (tests)
 *  File       : StaffApiIntegrationTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : End-to-end test of /api/staff on H2 with signed test tokens:
 *               seed IDs, single-table type queries, roles (401/403),
 *               create, count and soft delete. auth-service and RabbitMQ
 *               are mocked.
 *  Design ref : TRD 7.5, 15
 *  Traces to  : FR3, FR11
 * ============================================================================
 */
package uk.ac.kingston.ims.staff.api;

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
import uk.ac.kingston.ims.common.audit.AuditPublisher;
import uk.ac.kingston.ims.staff.client.AuthClient;
import uk.ac.kingston.ims.staff.support.TestTokens;

import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StaffApiIntegrationTest {

    private static final String NEW_DOCTOR = """
            {"staffType":"DOCTOR","fullName":"Integration Doctor","email":"it.doc@example.test",
             "registrationNumber":"GMC-IT-1","department":"Cardiology","specialisation":"Cardiology",
             "username":"it.doctor","password":"Secret@123"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthClient authClient;

    @MockitoBean
    private AuditPublisher auditPublisher;

    @Test
    void seed_danaIsDoctor500000_rajIsRadiologist500001() throws Exception {
        mockMvc.perform(get("/api/staff/500000").header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.staffType").value("DOCTOR"))
                .andExpect(jsonPath("$.canConfirmReports").value(true));
        mockMvc.perform(get("/api/staff/500001").header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.staffType").value("RADIOLOGIST"))
                .andExpect(jsonPath("$.canConfirmReports").value(false));
    }

    @Test
    void list_filteredByType_usesSingleTableDiscriminator() throws Exception {
        mockMvc.perform(get("/api/staff?type=RADIOLOGIST").header(HttpHeaders.AUTHORIZATION, TestTokens.admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(500001))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void list_unknownType_returns400() throws Exception {
        mockMvc.perform(get("/api/staff?type=NURSE").header(HttpHeaders.AUTHORIZATION, TestTokens.admin()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void noToken_returns401_andPatientToken_returns403() throws Exception {
        mockMvc.perform(get("/api/staff/500000")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/staff/500000").header(HttpHeaders.AUTHORIZATION, TestTokens.patient(100000L)))
                .andExpect(status().isForbidden());
    }

    @Test
    void doctorCannotCreateStaff() throws Exception {
        mockMvc.perform(post("/api/staff").header(HttpHeaders.AUTHORIZATION, TestTokens.doctor())
                        .contentType(MediaType.APPLICATION_JSON).content(NEW_DOCTOR))
                .andExpect(status().isForbidden());
    }

    @Test
    void create_missingType_returns400() throws Exception {
        mockMvc.perform(post("/api/staff").header(HttpHeaders.AUTHORIZATION, TestTokens.admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(NEW_DOCTOR.replace("\"staffType\":\"DOCTOR\",", "")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.staffType").exists());
    }

    @Test
    void createThenDelete_changesCounts() throws Exception {
        String admin = TestTokens.admin();
        String before = mockMvc.perform(get("/api/staff/count").header(HttpHeaders.AUTHORIZATION, admin))
                .andReturn().getResponse().getContentAsString();
        int doctorsBefore = JsonPath.read(before, "$.doctors");
        int totalBefore = JsonPath.read(before, "$.total");

        String body = mockMvc.perform(post("/api/staff").header(HttpHeaders.AUTHORIZATION, admin)
                        .contentType(MediaType.APPLICATION_JSON).content(NEW_DOCTOR))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.canConfirmReports").value(true))
                .andReturn().getResponse().getContentAsString();
        int newId = JsonPath.read(body, "$.id");
        verify(authClient).createUser(argThat(request -> "DOCTOR".equals(request.role())
                && request.personId() == newId));

        mockMvc.perform(get("/api/staff/count").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(jsonPath("$.doctors").value(doctorsBefore + 1))
                .andExpect(jsonPath("$.total").value(totalBefore + 1));

        mockMvc.perform(delete("/api/staff/" + newId).header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(status().isNoContent());
        verify(authClient).disableUser(newId);
        mockMvc.perform(get("/api/staff/count").header(HttpHeaders.AUTHORIZATION, admin))
                .andExpect(jsonPath("$.total").value(totalBefore));
    }
}
