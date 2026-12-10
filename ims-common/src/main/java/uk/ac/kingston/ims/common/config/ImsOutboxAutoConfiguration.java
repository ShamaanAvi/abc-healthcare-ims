/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : ims-common
 *  File       : ImsOutboxAutoConfiguration.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Gives every service that has a database and RabbitMQ a
 *               transactional outbox: the ims_event_outbox table in its own
 *               database, the EventOutbox producers write to, the relay that
 *               publishes with confirmations, and an AuditPublisher that
 *               buffers audit events in the same outbox. The gateway has no
 *               database and is not affected.
 *  Design ref : ADR-P4 (transactional outbox), TRD Section 5, Section 9
 *  Traces to  : FR7, FR10, FR15, NFR3
 * ============================================================================
 */
package uk.ac.kingston.ims.common.config;

import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.JdbcUtils;
import org.springframework.jdbc.support.MetaDataAccessException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import uk.ac.kingston.ims.common.audit.AuditPublisher;
import uk.ac.kingston.ims.common.audit.OutboxAuditPublisher;
import uk.ac.kingston.ims.common.outbox.EventOutbox;
import uk.ac.kingston.ims.common.outbox.EventSender;
import uk.ac.kingston.ims.common.outbox.JdbcOutboxRepository;
import uk.ac.kingston.ims.common.outbox.OutboxProperties;
import uk.ac.kingston.ims.common.outbox.OutboxRelay;
import uk.ac.kingston.ims.common.outbox.OutboxRepository;
import uk.ac.kingston.ims.common.outbox.RabbitEventSender;
import uk.ac.kingston.ims.common.outbox.TransactionalEventOutbox;

import javax.sql.DataSource;
import java.sql.DatabaseMetaData;
import java.time.Clock;

/**
 * Transactional outbox for services with a DataSource and a RabbitMQ connection.
 */
@AutoConfiguration(after = CommonRabbitConfig.class, before = ImsAuditAutoConfiguration.class, afterName = {
        "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
        "org.springframework.boot.jdbc.autoconfigure.DataSourceTransactionManagerAutoConfiguration",
        "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration",
        "org.springframework.boot.amqp.autoconfigure.RabbitAutoConfiguration"})
@ConditionalOnClass({JdbcClient.class, RabbitTemplate.class})
@ConditionalOnBean({DataSource.class, ConnectionFactory.class, PlatformTransactionManager.class})
@EnableConfigurationProperties(OutboxProperties.class)
public class ImsOutboxAutoConfiguration {

    private static final String POSTGRESQL = "PostgreSQL";

    /**
     * The outbox table in this service's database, created on start-up if missing.
     *
     * @param dataSource the service's DataSource
     * @return the repository
     */
    @Bean
    @ConditionalOnMissingBean
    public OutboxRepository imsOutboxRepository(DataSource dataSource) {
        JdbcOutboxRepository repository = new JdbcOutboxRepository(JdbcClient.create(dataSource),
                isPostgreSql(dataSource));
        repository.createTableIfMissing();
        return repository;
    }

    /**
     * @param connectionFactory broker connection (confirms and returns must be enabled)
     * @param properties        outbox settings
     * @return the confirming sender
     */
    @Bean
    @ConditionalOnMissingBean
    public EventSender imsOutboxEventSender(ConnectionFactory connectionFactory, OutboxProperties properties) {
        return new RabbitEventSender(connectionFactory, properties.confirmTimeout());
    }

    /**
     * @param repository         outbox table
     * @param sender             broker adapter
     * @param transactionManager the service's transaction manager
     * @param properties         outbox settings
     * @return the relay (started and stopped with the application)
     */
    @Bean
    @ConditionalOnMissingBean
    public OutboxRelay imsOutboxRelay(OutboxRepository repository, EventSender sender,
                                      PlatformTransactionManager transactionManager, OutboxProperties properties) {
        return new OutboxRelay(repository, sender, new TransactionTemplate(transactionManager), properties,
                Clock.systemUTC());
    }

    /**
     * @param repository outbox table
     * @param jsonMapper Boot's mapper if present (the same one the AMQP converter uses)
     * @param relay      woken after each commit
     * @return the outbox producers write to
     */
    @Bean
    @ConditionalOnMissingBean
    public EventOutbox imsEventOutbox(OutboxRepository repository, ObjectProvider<JsonMapper> jsonMapper,
                                      OutboxRelay relay) {
        return new TransactionalEventOutbox(repository, jsonMapper.getIfAvailable(JsonMapper::new),
                Clock.systemUTC(), relay::wakeUp);
    }

    /**
     * Replaces the direct RabbitAuditPublisher, so audit events survive a broker outage.
     *
     * @param outbox             the service's outbox
     * @param transactionManager used for a new transaction when the event must not join the caller's
     * @return the audit publisher
     */
    @Bean
    @ConditionalOnMissingBean
    public AuditPublisher auditPublisher(EventOutbox outbox, PlatformTransactionManager transactionManager) {
        TransactionTemplate newTransaction = new TransactionTemplate(transactionManager);
        newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        return new OutboxAuditPublisher(outbox, newTransaction);
    }

    private static boolean isPostgreSql(DataSource dataSource) {
        try {
            String product = JdbcUtils.extractDatabaseMetaData(dataSource, DatabaseMetaData::getDatabaseProductName);
            return POSTGRESQL.equalsIgnoreCase(product);
        } catch (MetaDataAccessException unknown) {
            return false; // plain FOR UPDATE still works, it only waits instead of skipping
        }
    }
}
