/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : ImsOpenApiAutoConfiguration.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Gives every service's OpenAPI document a title and a "Bearer
 *               JWT" security scheme, so endpoints can be tried from Swagger
 *               UI with a token from /api/auth/login.
 *  Design ref : CWK1 Table 12 (API contracts), TRD Section 2 (springdoc)
 *  Traces to  : NFR7, S-5
 * ============================================================================
 */
package uk.ac.kingston.ims.common.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

/** OpenAPI metadata shared by all services; active only when springdoc is present. */
@AutoConfiguration
@ConditionalOnClass(OpenAPI.class)
public class ImsOpenApiAutoConfiguration {

    /** Name of the security scheme referenced by every operation. */
    public static final String BEARER_SCHEME = "bearerAuth";

    /**
     * @param environment supplies {@code spring.application.name}
     * @return OpenAPI document header with JWT bearer security
     */
    @Bean
    @ConditionalOnMissingBean
    public OpenAPI imsOpenApi(Environment environment) {
        String serviceName = environment.getProperty("spring.application.name", "ims-service");
        return new OpenAPI()
                .info(new Info()
                        .title("ABC Healthcare IMS - " + serviceName)
                        .version("0.1.0")
                        .description("CI7250 CWK2 prototype. Obtain a token from POST /api/auth/login "
                                + "and use the Authorize button."))
                .components(new Components().addSecuritySchemes(BEARER_SCHEME, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME));
    }
}
