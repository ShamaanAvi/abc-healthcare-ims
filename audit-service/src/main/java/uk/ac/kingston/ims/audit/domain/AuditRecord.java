/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : audit-service
 *  File       : AuditRecord.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : One stored audit event: who did what to which record, for
 *               which patient, and with what outcome. Append-only: there are
 *               no setters, no update and no delete anywhere in the service.
 *               IDs only, never names or clinical text.
 *  Design ref : CWK1 Fig. 2 (audit), TRD 5 (AuditEvent), TRD 7.10
 *  Traces to  : FR15, NFR2
 * ============================================================================
 */
package uk.ac.kingston.ims.audit.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;
import uk.ac.kingston.ims.common.events.AuditAction;
import uk.ac.kingston.ims.common.events.AuditEvent;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** JPA entity for table {@code audit_record}; {@code @Immutable}: Hibernate never issues an UPDATE. */
@Entity
@Immutable
@Table(name = "audit_record", indexes = {
        @Index(name = "idx_audit_patient_time", columnList = "patient_id, occurred_at"),
        @Index(name = "idx_audit_time", columnList = "occurred_at")})
public class AuditRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** ID of the source event; unique, so a redelivered event is stored once. */
    @Column(name = "event_id", nullable = false, unique = true, updatable = false)
    private UUID eventId;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;

    @Column(name = "actor_id", updatable = false)
    private Long actorId;

    @Column(name = "actor_role", length = 20, updatable = false)
    private String actorRole;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, updatable = false)
    private AuditAction action;

    @Column(name = "resource_type", nullable = false, length = 30, updatable = false)
    private String resourceType;

    @Column(name = "resource_id", length = 64, updatable = false)
    private String resourceId;

    @Column(name = "patient_id", updatable = false)
    private Long patientId;

    @Column(name = "source_service", nullable = false, length = 40, updatable = false)
    private String sourceService;

    @Column(nullable = false, length = 10, updatable = false)
    private String outcome;

    /** Required by JPA. */
    protected AuditRecord() {
    }

    /**
     * Copies an event into a new, unsaved record.
     *
     * @param event      the audit event
     * @param receivedAt when audit-service received it
     * @return the record
     * @throws IllegalArgumentException if the action is not an {@link AuditAction}
     * @throws NullPointerException     if a required field is missing
     */
    public static AuditRecord from(AuditEvent event, Instant receivedAt) {
        AuditRecord record = new AuditRecord();
        record.eventId = Objects.requireNonNull(event.eventId(), "eventId");
        record.occurredAt = Objects.requireNonNull(event.occurredAt(), "occurredAt");
        record.receivedAt = Objects.requireNonNull(receivedAt, "receivedAt");
        record.actorId = event.actorId();
        record.actorRole = event.actorRole();
        record.action = AuditAction.valueOf(Objects.requireNonNull(event.action(), "action"));
        record.resourceType = Objects.requireNonNull(event.resourceType(), "resourceType");
        record.resourceId = event.resourceId();
        record.patientId = event.patientId();
        record.sourceService = Objects.requireNonNull(event.sourceService(), "sourceService");
        record.outcome = Objects.requireNonNull(event.outcome(), "outcome");
        return record;
    }

    /** @return record ID */
    public Long getId() {
        return id;
    }

    /** @return source event ID */
    public UUID getEventId() {
        return eventId;
    }

    /** @return when the action happened */
    public Instant getOccurredAt() {
        return occurredAt;
    }

    /** @return when audit-service stored it */
    public Instant getReceivedAt() {
        return receivedAt;
    }

    /** @return user ID of the actor, or null */
    public Long getActorId() {
        return actorId;
    }

    /** @return role of the actor, or null */
    public String getActorRole() {
        return actorRole;
    }

    /** @return the action */
    public AuditAction getAction() {
        return action;
    }

    /** @return kind of record */
    public String getResourceType() {
        return resourceType;
    }

    /** @return record ID as text, or null */
    public String getResourceId() {
        return resourceId;
    }

    /** @return owning patient, or null */
    public Long getPatientId() {
        return patientId;
    }

    /** @return publishing service */
    public String getSourceService() {
        return sourceService;
    }

    /** @return SUCCESS, DENIED or FAILURE */
    public String getOutcome() {
        return outcome;
    }
}
