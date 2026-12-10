/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : RevocationAutoConfigurationTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Boots the auto-configured security chain with the real
 *               event-driven revocation list and drives it through the
 *               listener's handlers (what RabbitMQ would deliver): 503 before
 *               any snapshot, 200 once current, 401 for a disabled account,
 *               other users unaffected.
 *  Design ref : ADR-P6
 *  Traces to  : FR2, FR3, NFR1
 * ============================================================================
 */
package uk.ac.kingston.ims.common.support;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import uk.ac.kingston.ims.common.audit.AuditPublisher;
import uk.ac.kingston.ims.common.events.AccountDisabledEvent;
import uk.ac.kingston.ims.common.events.RevokedAccountsSnapshot;
import uk.ac.kingston.ims.common.messaging.RevocationEventListener;
import uk.ac.kingston.ims.common.security.AccessTokenVerifier;
import uk.ac.kingston.ims.common.security.RevocationStateUnavailableException;
import uk.ac.kingston.ims.common.security.Roles;
import uk.ac.kingston.ims.common.security.TestTokens;

import java.util.Set;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = TestServiceApplication.class, properties = {
        "spring.application.name=revocation-test",
        "ims.jwt.secret=" + TestTokens.SECRET,
        "ims.security.public-paths=/public/**"
})
@AutoConfigureMockMvc
class RevocationAutoConfigurationTest {

    private static final String BEARER = "Bearer ";
    private static final long PATIENT_USER_ID = 40L;
    private static final long DOCTOR_USER_ID = 41L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RevocationEventListener revocationEventListener;

    @MockitoBean
    private AuditPublisher auditPublisher;

    /** One method, because the steps depend on each other's state (one shared context). */
    @Test
    void revocationLifecycle_failsClosedThenRevokesOnlyTheDisabledAccount() throws Exception {
        String patientToken = BEARER + TestTokens.valid(PATIENT_USER_ID, Roles.PATIENT, 100050L);
        String doctorToken = BEARER + TestTokens.valid(DOCTOR_USER_ID, Roles.DOCTOR, 500050L);

        // 1. No snapshot yet: the instance cannot know who is disabled, so it refuses (fail closed)
        mockMvc.perform(get("/api/me").header("Authorization", patientToken))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.message").value(RevocationStateUnavailableException.MESSAGE));

        // 2. Snapshot arrives (nobody disabled): both users work
        revocationEventListener.onSnapshot(RevokedAccountsSnapshot.of(Set.of()));
        mockMvc.perform(get("/api/me").header("Authorization", patientToken)).andExpect(status().isOk());
        mockMvc.perform(get("/api/me").header("Authorization", doctorToken)).andExpect(status().isOk());

        // 3. The patient's account is disabled: their old token is refused at once
        revocationEventListener.onAccountDisabled(AccountDisabledEvent.of(PATIENT_USER_ID));
        mockMvc.perform(get("/api/me").header("Authorization", patientToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(AccessTokenVerifier.REVOKED_MESSAGE));
        mockMvc.perform(get("/api/me").header("Authorization", doctorToken)).andExpect(status().isOk());

        // 4. A later snapshot that still lists the patient keeps them revoked
        revocationEventListener.onSnapshot(RevokedAccountsSnapshot.of(Set.of(PATIENT_USER_ID)));
        mockMvc.perform(get("/api/me").header("Authorization", patientToken)).andExpect(status().isUnauthorized());

        // 5. A public path still needs no token
        mockMvc.perform(get("/public/ping")).andExpect(status().isOk());
    }
}
