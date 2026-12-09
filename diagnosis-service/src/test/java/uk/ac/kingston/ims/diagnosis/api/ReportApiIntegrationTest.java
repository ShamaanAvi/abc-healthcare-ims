/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : diagnosis-service (tests)
 *  File       : ReportApiIntegrationTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Full-stack tests on H2: draft, confirm, confirm again (409),
 *               revise after confirmation (409), one report per image,
 *               pending queue, patient views and role checks.
 *  Design ref : CWK1 Fig. 5, TRD 7.8, TRD 15
 *  Traces to  : FR4, FR8, FR9, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.diagnosis.api;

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
import uk.ac.kingston.ims.common.events.ReportConfirmedEvent;
import uk.ac.kingston.ims.diagnosis.client.ImageSummaryResponse;
import uk.ac.kingston.ims.diagnosis.client.ImagingClient;
import uk.ac.kingston.ims.diagnosis.messaging.ReportEventPublisher;
import uk.ac.kingston.ims.diagnosis.support.TestTokens;

import java.util.UUID;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReportApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ImagingClient imagingClient;

    @MockitoBean
    private ReportEventPublisher eventPublisher;

    @MockitoBean
    private AuditPublisher auditPublisher;

    private long draftFor(UUID imageId, long patientId) throws Exception {
        when(imagingClient.getImage(imageId)).thenReturn(new ImageSummaryResponse(imageId, patientId, "CT"));
        String body = mockMvc.perform(post("/api/reports").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"imageId\":\"" + imageId + "\",\"findings\":\"Synthetic findings\","
                                + "\"diagnosis\":\"Synthetic diagnosis\"}")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.radiologist()))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.patientId").value(patientId))
                .andExpect(jsonPath("$.modality").value("CT"))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @Test
    void draftConfirmThenConfirmAgainIsConflict() throws Exception {
        long reportId = draftFor(UUID.randomUUID(), 100201L);

        mockMvc.perform(put("/api/reports/{id}/confirm", reportId)
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.confirmedBy").value(500000));

        mockMvc.perform(put("/api/reports/{id}/confirm", reportId)
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Report already confirmed"));

        mockMvc.perform(put("/api/reports/{id}", reportId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"findings\":\"x\",\"diagnosis\":\"y\"}")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.radiologist()))
                .andExpect(status().isConflict());

        verify(eventPublisher, times(1)).publishReportConfirmed(any(ReportConfirmedEvent.class));
    }

    @Test
    void oneReportPerImage() throws Exception {
        UUID imageId = UUID.randomUUID();
        draftFor(imageId, 100202L);

        mockMvc.perform(post("/api/reports").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"imageId\":\"" + imageId + "\",\"findings\":\"f\",\"diagnosis\":\"d\"}")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.radiologist()))
                .andExpect(status().isConflict());
    }

    @Test
    void authorRevisesDraftAndDoctorSeesItPending() throws Exception {
        long reportId = draftFor(UUID.randomUUID(), 100203L);

        mockMvc.perform(put("/api/reports/{id}", reportId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"findings\":\"Revised findings\",\"diagnosis\":\"Revised diagnosis\"}")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.radiologist()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.findings").value("Revised findings"));

        mockMvc.perform(get("/api/reports/pending").header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem((int) reportId)))
                .andExpect(jsonPath("$[*].status", everyItem(is("DRAFT"))));
    }

    @Test
    void patientSeesOnlyOwnConfirmedReports() throws Exception {
        long patientId = 100204L;
        long draftId = draftFor(UUID.randomUUID(), patientId);
        long confirmedId = draftFor(UUID.randomUUID(), patientId);
        mockMvc.perform(put("/api/reports/{id}/confirm", confirmedId)
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/reports").header(HttpHeaders.AUTHORIZATION, TestTokens.patient(patientId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem((int) confirmedId)))
                .andExpect(jsonPath("$[*].id", not(hasItem((int) draftId))));
        mockMvc.perform(get("/api/reports/{id}", draftId)
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.patient(patientId)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/reports/{id}", confirmedId)
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.patient(100299L)))
                .andExpect(status().isForbidden());
    }

    @Test
    void seedGivesPaulConfirmedXrayReportAndDraftCtReport() throws Exception {
        mockMvc.perform(get("/api/reports").param("patientId", "100000")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].modality").value("CT"))        // newest first
                .andExpect(jsonPath("$[0].status").value("DRAFT"))
                .andExpect(jsonPath("$[1].status").value("CONFIRMED"))
                .andExpect(jsonPath("$[1].confirmedBy").value(500000));
        mockMvc.perform(get("/api/reports").header(HttpHeaders.AUTHORIZATION, TestTokens.patient(100000L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].imageId").value("00000000-0000-4000-8000-000000000101"));
    }

    @Test
    void rolesAreEnforced() throws Exception {
        String body = "{\"imageId\":\"" + UUID.randomUUID() + "\",\"findings\":\"f\",\"diagnosis\":\"d\"}";
        mockMvc.perform(post("/api/reports").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/reports").contentType(MediaType.APPLICATION_JSON).content(body)
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/reports/1/confirm").header(HttpHeaders.AUTHORIZATION, TestTokens.radiologist()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/reports/pending").header(HttpHeaders.AUTHORIZATION, TestTokens.patient(100000L)))
                .andExpect(status().isForbidden());
    }

    @Test
    void blankFindingsAreRejected() throws Exception {
        mockMvc.perform(post("/api/reports").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"imageId\":\"" + UUID.randomUUID() + "\",\"findings\":\" \",\"diagnosis\":\"d\"}")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.radiologist()))
                .andExpect(status().isBadRequest());
    }
}
