/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service
 *  File       : Charge.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : The price of one workflow task for one patient. Immutable.
 *               taskId is unique, so a task is never charged twice.
 *  Design ref : CWK1 Fig. 3 (Charge), TRD 7.9
 *  Traces to  : FR10, FR11
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

/** JPA entity for table {@code charge}. */
@Entity
@Table(name = "charge", indexes = @Index(name = "idx_charge_patient", columnList = "patient_id"))
public class Charge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "patient_id", nullable = false)
    private Long patientId;

    /** Workflow task that was charged; unique (idempotency). */
    @Column(name = "task_id", nullable = false, unique = true)
    private Long taskId;

    @Enumerated(EnumType.STRING)
    @Column(name = "task_type", nullable = false, length = 30)
    private TaskType taskType;

    /** Null for consultations. */
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private ImageModality modality;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** Required by JPA. */
    protected Charge() {
    }

    private Charge(long taskId, long patientId, TaskType taskType, ImageModality modality, BigDecimal amount,
                   Instant createdAt) {
        this.taskId = taskId;
        this.patientId = patientId;
        this.taskType = Objects.requireNonNull(taskType, "taskType");
        this.modality = modality;
        this.amount = Objects.requireNonNull(amount, "amount");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
    }

    /**
     * @param taskId    workflow task ID
     * @param patientId patient ID
     * @param taskType  task type
     * @param modality  modality, or null for a consultation
     * @param amount    price from the pricing strategy
     * @param createdAt when the task happened
     * @return the new, unsaved charge
     */
    public static Charge forTask(long taskId, long patientId, TaskType taskType, ImageModality modality,
                                 BigDecimal amount, Instant createdAt) {
        return new Charge(taskId, patientId, taskType, modality, amount, createdAt);
    }

    /** @return charge ID */
    public Long getId() {
        return id;
    }

    /** @return patient ID */
    public Long getPatientId() {
        return patientId;
    }

    /** @return charged task ID */
    public Long getTaskId() {
        return taskId;
    }

    /** @return task type */
    public TaskType getTaskType() {
        return taskType;
    }

    /** @return modality, or null */
    public ImageModality getModality() {
        return modality;
    }

    /** @return amount in GBP */
    public BigDecimal getAmount() {
        return amount;
    }

    /** @return when the task happened */
    public Instant getCreatedAt() {
        return createdAt;
    }
}
