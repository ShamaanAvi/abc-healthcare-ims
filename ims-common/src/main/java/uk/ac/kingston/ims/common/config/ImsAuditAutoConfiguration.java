/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : ImsAuditAutoConfiguration.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Wires the RabbitMQ AuditPublisher, the PatientAccessGuard and
 *               the AccessAuditor into any service that has RabbitMQ and
 *               Spring Security.
 *  Design ref : TRD Section 5 and 6
 *  Traces to  : FR4, FR15, S-4
 * ============================================================================
 */
package uk.ac.kingston.ims.common.config;

import org.springframework.amqp.rabbit.core.RabbitOperations;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.security.core.context.SecurityContextHolder;
import uk.ac.kingston.ims.common.audit.AccessAuditor;
import uk.ac.kingston.ims.common.audit.AuditPublisher;
import uk.ac.kingston.ims.common.audit.PatientAccessGuard;
import uk.ac.kingston.ims.common.audit.RabbitAuditPublisher;

/** Audit publishing and the patient ownership guard. */
@AutoConfiguration(after = CommonRabbitConfig.class)
@ConditionalOnClass({RabbitTemplate.class, SecurityContextHolder.class})
public class ImsAuditAutoConfiguration {

    /** Used when {@code spring.application.name} is not set. */
    private static final String UNKNOWN_SERVICE = "unknown-service";

    /**
     * @param rabbitOperations Boot-configured RabbitTemplate
     * @return the audit publisher
     */
    @Bean
    @ConditionalOnMissingBean
    public AuditPublisher auditPublisher(RabbitOperations rabbitOperations) {
        return new RabbitAuditPublisher(rabbitOperations);
    }

    /**
     * @param auditPublisher where DENIED events go
     * @param environment    supplies {@code spring.application.name}
     * @return the ownership guard
     */
    /**
     * @param auditPublisher where the events go
     * @param environment    supplies {@code spring.application.name}
     * @return the auditor for refusals and list reads
     */
    @Bean
    @ConditionalOnMissingBean
    public AccessAuditor accessAuditor(AuditPublisher auditPublisher, Environment environment) {
        return new AccessAuditor(auditPublisher,
                environment.getProperty("spring.application.name", UNKNOWN_SERVICE));
    }

    @Bean
    @ConditionalOnMissingBean
    public PatientAccessGuard patientAccessGuard(AuditPublisher auditPublisher, Environment environment) {
        return new PatientAccessGuard(auditPublisher,
                environment.getProperty("spring.application.name", UNKNOWN_SERVICE));
    }
}
