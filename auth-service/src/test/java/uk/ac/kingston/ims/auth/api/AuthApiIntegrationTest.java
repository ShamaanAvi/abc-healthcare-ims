/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service (tests)
 *  File       : AuthApiIntegrationTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Boots auth-service on H2 with the seed users and exercises
 *               the HTTP API: login success/failure, /me with and without a
 *               token, internal user creation (201/409/400/403) and
 *               disabling a login.
 *  Design ref : TRD 7.3 and 15 (web slice with 401/403 cases)
 *  Traces to  : FR1, FR2, FR3, FR4, NFR-Q2
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import uk.ac.kingston.ims.auth.messaging.AccountEventPublisher;
import uk.ac.kingston.ims.auth.repository.UserAccountRepository;
import uk.ac.kingston.ims.common.audit.AuditPublisher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthApiIntegrationTest {

    private static final String BEARER = "Bearer ";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @MockitoBean
    private AuditPublisher auditPublisher;

    @MockitoBean
    private AccountEventPublisher accountEventPublisher;

    @Test
    void seed_createsSixDemoAccounts() {
        assertThat(userAccountRepository.count()).isGreaterThanOrEqualTo(6);
        assertThat(userAccountRepository.findByUsername("paul.patient").orElseThrow().getPersonId())
                .isEqualTo(100000L);
    }

    @Test
    void login_admin_returnsTokenAndIdentity() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"Admin@123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.expiresAt").exists())
                .andExpect(jsonPath("$.username").value("admin"))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.personId").doesNotExist());
    }

    @Test
    void login_wrongPassword_returns401ApiError() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"nope\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message").value("Invalid username or password"))
                .andExpect(jsonPath("$.path").value("/api/auth/login"));
    }

    @Test
    void login_missingFields_returns400WithFieldErrors() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.username").value("username is required"))
                .andExpect(jsonPath("$.fieldErrors.password").value("password is required"));
    }

    @Test
    void me_withToken_returnsOwnAccount_andWithoutToken401() throws Exception {
        String token = loginToken("dana.doctor", "Doctor@123");

        mockMvc.perform(get("/api/auth/me").header("Authorization", BEARER + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("DOCTOR"))
                .andExpect(jsonPath("$.personId").value(500000))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void internalCreate_asAdmin_returns201_thenDuplicate409() throws Exception {
        String adminToken = loginToken("admin", "Admin@123");
        String body = "{\"username\":\"grace.hopper\",\"password\":\"Grace@1234\",\"role\":\"PATIENT\",\"personId\":100050}";

        mockMvc.perform(post("/internal/users").header("Authorization", BEARER + adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.enabled").value(true));
        mockMvc.perform(post("/internal/users").header("Authorization", BEARER + adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        loginToken("grace.hopper", "Grace@1234"); // the new login works
    }

    @Test
    void internalCreate_asDoctor_returns403() throws Exception {
        mockMvc.perform(post("/internal/users").header("Authorization", BEARER + loginToken("dana.doctor", "Doctor@123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"x.y\",\"password\":\"Passw0rd!\",\"role\":\"PATIENT\",\"personId\":100060}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void internalCreate_invalidBody_returns400() throws Exception {
        mockMvc.perform(post("/internal/users").header("Authorization", BEARER + loginToken("admin", "Admin@123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"a b\",\"password\":\"short\",\"role\":\"PATIENT\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.username").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void internalCreate_patientWithoutPersonId_returns400() throws Exception {
        mockMvc.perform(post("/internal/users").header("Authorization", BEARER + loginToken("admin", "Admin@123"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"no.person\",\"password\":\"Passw0rd!\",\"role\":\"PATIENT\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Role PATIENT requires a personId"));
    }

    @Test
    void disable_blocksFutureLogins() throws Exception {
        String adminToken = loginToken("admin", "Admin@123");
        mockMvc.perform(post("/internal/users").header("Authorization", BEARER + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"temp.patient\",\"password\":\"Temp@1234\",\"role\":\"PATIENT\",\"personId\":100070}"))
                .andExpect(status().isCreated());

        mockMvc.perform(put("/internal/users/person/100070/disable").header("Authorization", BEARER + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"temp.patient\",\"password\":\"Temp@1234\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Account is disabled"));

        // ADR-P6: the committed disable is announced and appears in the next snapshot
        long userId = userAccountRepository.findByUsername("temp.patient").orElseThrow().getId();
        verify(accountEventPublisher).publishAccountDisabled(userId);
        assertThat(userAccountRepository.findDisabledUserIds()).contains(userId);
        assertThat(userAccountRepository.findDisabledUserIds())
                .doesNotContain(userAccountRepository.findByUsername("admin").orElseThrow().getId());
    }

    private String loginToken(String username, String password) throws Exception {
        String response = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.token");
    }
}
