/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : ImsWebAutoConfiguration.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Registers the shared GlobalExceptionHandler and the
 *               correlation-ID filter in every servlet (Spring MVC) service.
 *               Inactive in the reactive api-gateway.
 *  Design ref : TRD Section 5, 11 and 16
 *  Traces to  : NFR-Q2, C-7, S-4
 * ============================================================================
 */
package uk.ac.kingston.ims.common.config;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.servlet.DispatcherServlet;
import uk.ac.kingston.ims.common.audit.AccessAuditor;
import uk.ac.kingston.ims.common.error.GlobalExceptionHandler;
import uk.ac.kingston.ims.common.web.CorrelationIdFilter;

/** Servlet-side web plumbing shared by every business service. */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass({DispatcherServlet.class, AccessDeniedException.class})
public class ImsWebAutoConfiguration {

    /**
     * The shared {@code @RestControllerAdvice}.
     *
     * @param accessAuditor audits refusals by role, when the service has auditing
     * @return exception handler producing {@code ApiError} bodies
     */
    @Bean
    @ConditionalOnMissingBean
    public GlobalExceptionHandler globalExceptionHandler(ObjectProvider<AccessAuditor> accessAuditor) {
        return new GlobalExceptionHandler(accessAuditor.getIfAvailable());
    }

    /**
     * Runs the correlation-ID filter before everything else, including security,
     * so even 401 responses carry the ID.
     *
     * @return filter registration
     */
    @Bean
    public FilterRegistrationBean<CorrelationIdFilter> correlationIdFilter() {
        FilterRegistrationBean<CorrelationIdFilter> registration =
                new FilterRegistrationBean<>(new CorrelationIdFilter());
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }
}
