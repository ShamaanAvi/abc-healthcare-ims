/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common (tests)
 *  File       : ImsCommonAutoConfigurationTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Boots TestServiceApplication with the real ims-common
 *               auto-configurations and checks 401/403/404/400/500 handling,
 *               the ApiError shape, correlation IDs and the DENIED audit,
 *               plus the readable 400/404 messages added in Phase 8.
 *  Design ref : TRD Section 6, 11, 15 (web slice with 401/403 cases)
 *  Traces to  : FR4, FR15, NFR-Q2, S-4
 * ============================================================================
 */
package uk.ac.kingston.ims.common.support;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import uk.ac.kingston.ims.common.audit.AuditPublisher;
import uk.ac.kingston.ims.common.audit.PatientAccessGuard;
import uk.ac.kingston.ims.common.events.AuditEvent;
import uk.ac.kingston.ims.common.security.InMemoryRevocationList;
import uk.ac.kingston.ims.common.security.Roles;
import uk.ac.kingston.ims.common.security.TestTokens;
import uk.ac.kingston.ims.common.web.CorrelationId;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = TestServiceApplication.class, properties = {
        "spring.application.name=test-service",
        "ims.jwt.secret=" + TestTokens.SECRET,
        "ims.security.public-paths=/public/**"
})
@AutoConfigureMockMvc
class ImsCommonAutoConfigurationTest {

    private static final String BEARER = "Bearer ";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuditPublisher auditPublisher;

    @Autowired
    private InMemoryRevocationList revocationList;

    /** No broker in tests: give the revocation list the snapshot auth-service would send. */
    @BeforeEach
    void revocationStateIsCurrent() {
        revocationList.replaceAll(Set.of());
    }

    @Test
    void noToken_returns401ApiError() throws Exception {
        mockMvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value("Authentication is required"))
                .andExpect(jsonPath("$.path").value("/api/me"))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.correlationId").exists());
    }

    @Test
    void expiredToken_returns401WithReason() throws Exception {
        Instant twoHoursAgo = Instant.now().minus(Duration.ofHours(2));
        String expired = TestTokens.token(1L, Roles.ADMIN, null, twoHoursAgo,
                twoHoursAgo.plus(Duration.ofHours(1)), TestTokens.SECRET);

        mockMvc.perform(get("/api/me").header("Authorization", BEARER + expired))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Token has expired"));
    }

    @Test
    void validToken_exposesCurrentUser() throws Exception {
        mockMvc.perform(get("/api/me").header("Authorization", BEARER + TestTokens.valid(3L, Roles.DOCTOR, 500000L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(3))
                .andExpect(jsonPath("$.role").value("DOCTOR"))
                .andExpect(jsonPath("$.personId").value(500000));
    }

    @Test
    void publicPath_needsNoToken() throws Exception {
        mockMvc.perform(get("/public/ping")).andExpect(status().isOk());
    }

    @Test
    void wrongRole_returns403ApiError() throws Exception {
        mockMvc.perform(get("/api/admin-only")
                        .header("Authorization", BEARER + TestTokens.valid(3L, Roles.DOCTOR, 500000L)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));

        verify(auditPublisher).publish(argThat(event ->
                "DENIED".equals(event.action())
                        && "ENDPOINT".equals(event.resourceType())
                        && "GET /api/admin-only".equals(event.resourceId())
                        && Long.valueOf(3L).equals(event.actorId())
                        && event.patientId() == null));
    }

    @Test
    void rightRole_isAllowed() throws Exception {
        mockMvc.perform(get("/api/admin-only").header("Authorization", BEARER + TestTokens.valid(1L, Roles.ADMIN, null)))
                .andExpect(status().isOk());
    }

    @Test
    void notFoundException_returns404WithCorrelationIdFromHeader() throws Exception {
        mockMvc.perform(get("/api/things/42")
                        .header("Authorization", BEARER + TestTokens.valid(1L, Roles.ADMIN, null))
                        .header(CorrelationId.HEADER, "test-correlation-1"))
                .andExpect(status().isNotFound())
                .andExpect(header().string(CorrelationId.HEADER, "test-correlation-1"))
                .andExpect(jsonPath("$.message").value("Thing 42 not found"))
                .andExpect(jsonPath("$.correlationId").value("test-correlation-1"));
    }

    @Test
    void invalidBody_returns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/things")
                        .header("Authorization", BEARER + TestTokens.valid(1L, Roles.ADMIN, null))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.name").value("name is required"));
    }

    @Test
    void malformedJson_returns400ApiError() throws Exception {
        mockMvc.perform(post("/api/things")
                        .header("Authorization", BEARER + TestTokens.valid(1L, Roles.ADMIN, null))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void unexpectedException_returns500WithoutDetails() throws Exception {
        mockMvc.perform(get("/api/boom").header("Authorization", BEARER + TestTokens.valid(1L, Roles.ADMIN, null)))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"))
                .andExpect(content().string(not(containsString("internal detail"))));
    }

    @Test
    void patientReadingOtherPatient_returns403AndPublishesDenied() throws Exception {
        String paulToken = TestTokens.valid(4L, Roles.PATIENT, 100000L);

        mockMvc.perform(get("/api/patients/100000/data").header("Authorization", BEARER + paulToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/patients/100001/data").header("Authorization", BEARER + paulToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(PatientAccessGuard.FORBIDDEN_MESSAGE));

        verify(auditPublisher).publish(argThat(event ->
                "DENIED".equals(event.action())
                        && AuditEvent.OUTCOME_DENIED.equals(event.outcome())
                        && Long.valueOf(100001L).equals(event.patientId())
                        && "test-service".equals(event.sourceService())));
    }

    private String admin() {
        return BEARER + TestTokens.valid(1L, Roles.ADMIN, null);
    }

    @Test
    void wrongPathVariableType_names400ParameterWithoutEchoingIt() throws Exception {
        mockMvc.perform(get("/api/things/abc").header("Authorization", admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Parameter 'id' must be a whole number"))
                .andExpect(jsonPath("$.fieldErrors.id").value("must be a whole number"));
    }

    @Test
    void unknownEnumQueryValue_listsTheAllowedValues() throws Exception {
        mockMvc.perform(get("/api/paint").param("colour", "GREEN").header("Authorization", admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Parameter 'colour' must be one of [RED, BLUE]"));
    }

    @Test
    void constraintOnQueryParameter_namesTheParameter() throws Exception {
        mockMvc.perform(get("/api/paint").param("colour", "RED").param("page", "-1").param("size", "500")
                        .header("Authorization", admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("page must be greater than or equal to 0")))
                .andExpect(jsonPath("$.fieldErrors.size").value("must be less than or equal to 100"));
    }

    @Test
    void unknownEnumInBody_namesTheField() throws Exception {
        mockMvc.perform(post("/api/paint").header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"colour\":\"GREEN\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Request body field 'colour' must be one of [RED, BLUE]"))
                .andExpect(jsonPath("$.fieldErrors.colour").value("must be one of [RED, BLUE]"));
    }

    @Test
    void wrongTypeInNestedBodyField_givesTheDottedPath() throws Exception {
        mockMvc.perform(post("/api/paint").header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"coat\":{\"layers\":\"two\"}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors['coat.layers']").value("must be a whole number"));
    }

    @Test
    void malformedJson_saysSo() throws Exception {
        mockMvc.perform(post("/api/paint").header("Authorization", admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Request body is not valid JSON"));
    }

    @Test
    void unknownPath_returns404NamingTheEndpoint() throws Exception {
        mockMvc.perform(get("/api/nothing/here").header("Authorization", admin()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("No endpoint GET /api/nothing/here"))
                .andExpect(content().string(not(containsString("static resource"))));
    }
}
