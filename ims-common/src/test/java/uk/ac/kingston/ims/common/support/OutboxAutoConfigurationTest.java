/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : OutboxAutoConfigurationTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Tests when the outbox is wired: a service with a database
 *               and RabbitMQ (confirms on) gets the outbox, the relay and the
 *               outbox audit publisher, and the table is created; without
 *               confirms the context refuses to start; without a database
 *               (the gateway case) audit events still go straight to Rabbit.
 *  Design ref : ADR-P4 (transactional outbox), TRD Section 5
 *  Traces to  : FR15, NFR3
 * ============================================================================
 */
package uk.ac.kingston.ims.common.support;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.core.simple.JdbcClient;
import uk.ac.kingston.ims.common.audit.AuditPublisher;
import uk.ac.kingston.ims.common.audit.OutboxAuditPublisher;
import uk.ac.kingston.ims.common.audit.RabbitAuditPublisher;
import uk.ac.kingston.ims.common.config.CommonRabbitConfig;
import uk.ac.kingston.ims.common.config.ImsAuditAutoConfiguration;
import uk.ac.kingston.ims.common.config.ImsOutboxAutoConfiguration;
import uk.ac.kingston.ims.common.outbox.EventOutbox;
import uk.ac.kingston.ims.common.outbox.JdbcOutboxRepository;
import uk.ac.kingston.ims.common.outbox.OutboxRelay;

import javax.sql.DataSource;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OutboxAutoConfigurationTest {

    private static final String DATA_SOURCE = "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration";
    private static final String TX_MANAGER =
            "org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration";
    private static final String RABBIT = "org.springframework.boot.amqp.autoconfigure.RabbitAutoConfiguration";

    private static AutoConfigurations autoConfigurations(String... bootClassNames) throws ClassNotFoundException {
        Class<?>[] classes = new Class<?>[bootClassNames.length + 3];
        for (int index = 0; index < bootClassNames.length; index++) {
            classes[index] = Class.forName(bootClassNames[index]);
        }
        classes[bootClassNames.length] = CommonRabbitConfig.class;
        classes[bootClassNames.length + 1] = ImsOutboxAutoConfiguration.class;
        classes[bootClassNames.length + 2] = ImsAuditAutoConfiguration.class;
        return AutoConfigurations.of(classes);
    }

    private static String h2Url() {
        return "spring.datasource.url=jdbc:h2:mem:outbox-auto-" + UUID.randomUUID()
                + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1";
    }

    @Test
    void serviceWithDatabaseAndBroker_getsTheOutbox() throws ClassNotFoundException {
        new ApplicationContextRunner()
                .withConfiguration(autoConfigurations(DATA_SOURCE, TX_MANAGER, RABBIT))
                .withPropertyValues(h2Url(), "spring.rabbitmq.publisher-confirm-type=correlated",
                        "spring.rabbitmq.publisher-returns=true", "spring.rabbitmq.port=1")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(EventOutbox.class).hasSingleBean(OutboxRelay.class);
                    assertThat(context.getBean(AuditPublisher.class)).isInstanceOf(OutboxAuditPublisher.class);
                    long tables = JdbcClient.create(context.getBean(DataSource.class))
                            .sql("SELECT COUNT(*) FROM information_schema.tables WHERE table_name = ?")
                            .param(JdbcOutboxRepository.TABLE).query(Long.class).single();
                    assertThat(tables).isEqualTo(1);
                });
    }

    @Test
    void brokerWithoutConfirms_refusesToStart() throws ClassNotFoundException {
        new ApplicationContextRunner()
                .withConfiguration(autoConfigurations(DATA_SOURCE, TX_MANAGER, RABBIT))
                .withPropertyValues(h2Url(), "spring.rabbitmq.port=1")
                .run(context -> assertThat(context).hasFailed()
                        .getFailure().rootCause().hasMessageContaining("publisher-confirm-type"));
    }

    @Test
    void withoutDatabase_auditGoesStraightToTheBroker() throws ClassNotFoundException {
        new ApplicationContextRunner()
                .withConfiguration(autoConfigurations(RABBIT))
                .withPropertyValues("spring.rabbitmq.port=1")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(EventOutbox.class);
                    assertThat(context.getBean(AuditPublisher.class)).isInstanceOf(RabbitAuditPublisher.class);
                });
    }
}
