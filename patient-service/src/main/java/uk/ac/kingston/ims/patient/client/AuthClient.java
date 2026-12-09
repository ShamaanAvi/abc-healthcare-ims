/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : AuthClient.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Declarative HTTP interface to auth-service's internal user
 *               API. Spring generates the implementation; Eureka load
 *               balancing and TokenRelay (caller's JWT) are applied to the
 *               "auth-service" client group automatically.
 *  Design ref : CWK1 Fig. 2 (IAuthAPI), TRD 7.3 and 8
 *  Traces to  : FR1, FR2, S-5
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.client;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.HttpExchange;
import org.springframework.web.service.annotation.PostExchange;
import org.springframework.web.service.annotation.PutExchange;

/** Client for {@code auth-service /internal/users}. */
@HttpExchange("/internal/users")
public interface AuthClient {

    /**
     * Creates a login for a person.
     *
     * @param request username, password, role and personId
     * @return the created account
     * @throws org.springframework.web.client.HttpClientErrorException.Conflict if the username is taken
     */
    @PostExchange
    UserAccountResponse createUser(@RequestBody CreateUserRequest request);

    /**
     * Disables the login of a person.
     *
     * @param personId patient ID
     * @throws org.springframework.web.client.HttpClientErrorException.NotFound if the person has no login
     */
    @PutExchange("/person/{personId}/disable")
    void disableUser(@PathVariable long personId);
}
