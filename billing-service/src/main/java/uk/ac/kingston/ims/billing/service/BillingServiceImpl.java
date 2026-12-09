/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : billing-service
 *  File       : BillingServiceImpl.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Prices each TaskRecordedEvent with the strategy the factory
 *               selects and stores one Charge per task (duplicates ignored),
 *               builds PatientAccount read models, the summary and the
 *               price list.
 *  Design ref : CWK1 Fig. 2 (IBillingAPI), TRD 7.9
 *  Traces to  : FR4, FR10, FR11, FR15
 * ============================================================================
 */
package uk.ac.kingston.ims.billing.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uk.ac.kingston.ims.billing.domain.Charge;
import uk.ac.kingston.ims.billing.domain.ImageModality;
import uk.ac.kingston.ims.billing.domain.PatientAccount;
import uk.ac.kingston.ims.billing.domain.Tariff;
import uk.ac.kingston.ims.billing.domain.TaskType;
import uk.ac.kingston.ims.billing.pricing.PricingStrategy;
import uk.ac.kingston.ims.billing.pricing.PricingStrategyFactory;
import uk.ac.kingston.ims.billing.repository.ChargeRepository;
import uk.ac.kingston.ims.common.audit.AuditPublisher;
import uk.ac.kingston.ims.common.audit.PatientAccessGuard;
import uk.ac.kingston.ims.common.events.AuditAction;
import uk.ac.kingston.ims.common.events.AuditEvent;
import uk.ac.kingston.ims.common.events.TaskRecordedEvent;
import uk.ac.kingston.ims.common.security.AuthenticatedUser;
import uk.ac.kingston.ims.common.security.CurrentUser;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Implementation of {@link BillingService}. */
@Service
public class BillingServiceImpl implements BillingService {

    /** Name recorded as {@code sourceService} in audit events. */
    public static final String SERVICE_NAME = "billing-service";
    /** {@code resourceType} used in audit events. */
    public static final String RESOURCE_TYPE = "BILLING";

    private static final int MONEY_SCALE = 2;

    private static final Logger log = LoggerFactory.getLogger(BillingServiceImpl.class);

    private final ChargeRepository chargeRepository;
    private final PricingStrategyFactory pricingStrategyFactory;
    private final PatientAccessGuard patientAccessGuard;
    private final AuditPublisher auditPublisher;

    /**
     * @param chargeRepository       charge persistence
     * @param pricingStrategyFactory picks the strategy per task
     * @param patientAccessGuard     ownership rule with DENIED auditing
     * @param auditPublisher         audit event publisher
     */
    public BillingServiceImpl(ChargeRepository chargeRepository, PricingStrategyFactory pricingStrategyFactory,
                              PatientAccessGuard patientAccessGuard, AuditPublisher auditPublisher) {
        this.chargeRepository = chargeRepository;
        this.pricingStrategyFactory = pricingStrategyFactory;
        this.patientAccessGuard = patientAccessGuard;
        this.auditPublisher = auditPublisher;
    }

    @Override
    @Transactional
    public Optional<Charge> recordCharge(TaskRecordedEvent event) {
        if (chargeRepository.existsByTaskId(event.taskId())) { // Traces: FR10 (no double charging)
            log.info("Duplicate task ignored taskId={} eventId={}", event.taskId(), event.eventId());
            return Optional.empty();
        }
        TaskType taskType = TaskType.valueOf(event.taskType());
        ImageModality modality = event.modality() == null ? null : ImageModality.valueOf(event.modality());
        PricingStrategy strategy = pricingStrategyFactory.select(taskType, modality); // chosen at runtime
        BigDecimal amount = strategy.calculate(taskType); // Traces: FR10
        Charge charge = chargeRepository.save(Charge.forTask(event.taskId(), event.patientId(), taskType, modality,
                amount, event.occurredAt()));
        log.info("Charge recorded chargeId={} taskId={} patientId={} taskType={} modality={} amount={}",
                charge.getId(), charge.getTaskId(), charge.getPatientId(), taskType, modality, amount);
        return Optional.of(charge);
    }

    @Override
    @Transactional(readOnly = true)
    public PatientAccount getPatientAccount(long patientId) {
        patientAccessGuard.checkAccess(patientId, RESOURCE_TYPE, String.valueOf(patientId)); // Traces: FR4
        PatientAccount account = new PatientAccount(patientId,
                chargeRepository.findByPatientIdOrderByCreatedAtAsc(patientId));
        audit(String.valueOf(patientId), patientId); // Traces: FR15
        return account;
    }

    @Override
    @Transactional(readOnly = true)
    public BillingSummary getSummary() {
        BigDecimal total = chargeRepository.sumAllAmounts();
        BigDecimal totalCost = (total == null ? BigDecimal.ZERO : total).setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        return new BillingSummary(totalCost, chargeRepository.countBilledPatients(), chargeRepository.count());
    }

    @Override
    public List<TariffLine> getTariff() {
        List<TariffLine> lines = new ArrayList<>();
        for (TaskType taskType : TaskType.values()) {
            Map<ImageModality, BigDecimal> prices = new EnumMap<>(ImageModality.class);
            if (taskType != TaskType.CONSULTATION) {
                for (ImageModality modality : ImageModality.values()) {
                    prices.put(modality, pricingStrategyFactory.select(taskType, modality).calculate(taskType));
                }
            }
            lines.add(new TariffLine(taskType, Tariff.baseCost(taskType), prices));
        }
        return lines;
    }

    private void audit(String resourceId, Long patientId) {
        AuthenticatedUser caller = CurrentUser.optional().orElse(null);
        auditPublisher.publish(AuditEvent.create(caller == null ? null : caller.userId(),
                caller == null ? null : caller.role(), AuditAction.READ, RESOURCE_TYPE, resourceId, patientId,
                SERVICE_NAME, AuditEvent.OUTCOME_SUCCESS));
    }
}
