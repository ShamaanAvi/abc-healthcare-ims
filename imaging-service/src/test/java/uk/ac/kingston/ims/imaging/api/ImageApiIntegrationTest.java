/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service (tests)
 *  File       : ImageApiIntegrationTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : End-to-end test of /api/images on H2 with real local storage
 *               (target/test-images) and signed test tokens: seeds, multipart
 *               upload and download, filters, roles (401/403), ownership and
 *               validation errors. patient-service and RabbitMQ are mocked.
 *  Design ref : TRD 7.6, 15
 *  Traces to  : FR4, FR5, FR6, FR13
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import uk.ac.kingston.ims.common.audit.AuditPublisher;
import uk.ac.kingston.ims.imaging.client.PatientClient;
import uk.ac.kingston.ims.imaging.client.PatientExistsResponse;
import uk.ac.kingston.ims.imaging.messaging.ImageEventPublisher;
import uk.ac.kingston.ims.imaging.seed.SeedImagesRunner;
import uk.ac.kingston.ims.imaging.support.TestImages;
import uk.ac.kingston.ims.imaging.support.TestTokens;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ImageApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PatientClient patientClient;

    @MockitoBean
    private ImageEventPublisher eventPublisher;

    @MockitoBean
    private AuditPublisher auditPublisher;

    @BeforeEach
    void patientsAreActive() {
        when(patientClient.exists(anyLong())).thenReturn(new PatientExistsResponse(true, true));
    }

    private static MockMultipartHttpServletRequestBuilder uploadRequest(MockMultipartFile file, String token) {
        return multipart("/api/images").file(file)
                .param("patientId", "100001").param("modality", "MRI")
                .param("diseaseCategory", "BRAIN_CANCER").param("bodyPart", "Head")
                .header(HttpHeaders.AUTHORIZATION, token);
    }

    @Test
    void seed_paulHasXrayAndCt_withFilesInStorage() throws Exception {
        mockMvc.perform(get("/api/images?patientId=100000").header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(SeedImagesRunner.CT_IMAGE_ID.toString()))
                .andExpect(jsonPath("$.content[0].storageKey").doesNotExist());
        mockMvc.perform(get("/api/images/" + SeedImagesRunner.CT_IMAGE_ID + "/content")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.patient(100000L)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, "image/png"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    void radiologistUpload_returns201_publishesEvent_andFileCanBeDownloaded() throws Exception {
        byte[] png = TestImages.png();
        MockMultipartFile file = new MockMultipartFile("file", "brain.png", "image/png", png);

        String body = mockMvc.perform(uploadRequest(file, TestTokens.radiologist()))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.patientId").value(100001))
                .andExpect(jsonPath("$.modality").value("MRI"))
                .andExpect(jsonPath("$.uploadedBy").value(500001))
                .andReturn().getResponse().getContentAsString();
        String imageId = JsonPath.read(body, "$.id");
        verify(eventPublisher).publishImageUploaded(argThat(event -> event.imageId().toString().equals(imageId)
                && event.patientId() == 100001L && "MRI".equals(event.modality())));

        byte[] downloaded = mockMvc.perform(get("/api/images/" + imageId + "/content")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(downloaded).isEqualTo(png);
    }

    @Test
    void doctorCannotUpload_andNoTokenIs401() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "a.png", "image/png", TestImages.png());
        mockMvc.perform(uploadRequest(file, TestTokens.doctor())).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/images")).andExpect(status().isUnauthorized());
    }

    @Test
    void upload_spoofedFile_returns400() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "evil.png", "image/png", TestImages.fakePng());
        mockMvc.perform(uploadRequest(file, TestTokens.radiologist()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The file content does not match its type image/png"));
    }

    @Test
    void upload_unknownModality_returns400() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "a.png", "image/png", TestImages.png());
        mockMvc.perform(multipart("/api/images").file(file).param("patientId", "100001")
                        .param("modality", "ULTRASOUND").param("diseaseCategory", "OTHER")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.radiologist()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void patient_listsOnlyOwnImages_andCannotOpenAnotherPatientsImage() throws Exception {
        mockMvc.perform(get("/api/images").header(HttpHeaders.AUTHORIZATION, TestTokens.patient(100000L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].patientId").value(org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.is(100000))));
        mockMvc.perform(get("/api/images/" + SeedImagesRunner.XRAY_IMAGE_ID)
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.patient(100001L)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/images?patientId=100000")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.patient(100001L)))
                .andExpect(status().isForbidden());
    }

    @Test
    void list_filtersByModalityAndDate() throws Exception {
        mockMvc.perform(get("/api/images?patientId=100000&modality=XRAY")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(SeedImagesRunner.XRAY_IMAGE_ID.toString()));
        mockMvc.perform(get("/api/images?patientId=100000&from=2026-12-02&to=2026-12-02")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].modality").value("CT"));
        mockMvc.perform(get("/api/images?from=2026-12-02&to=2026-12-01")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(status().isBadRequest());
    }
}
