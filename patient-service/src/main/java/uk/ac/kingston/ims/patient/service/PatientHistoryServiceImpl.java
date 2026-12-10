/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : PatientHistoryServiceImpl.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Calls workflow, diagnosis and billing in parallel (virtual
 *               threads, a time limit per call), merges tasks, reports and
 *               charges into one date-ordered list and adds the total. A
 *               failed or slow source makes the result partial with a
 *               warning instead of failing the whole request. Tasks not yet
 *               charged (charges follow by event) also mark it partial, so a
 *               lagging total is never shown as final.
 *  Design ref : CWK1 Fig. 6 (history sequence), CWK1 Section 3.4 (S5),
 *               TRD 7.4.1
 *  Traces to  : FR4, FR12, NFR4
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import uk.ac.kingston.ims.common.security.AuthenticatedUser;
import uk.ac.kingston.ims.common.security.CurrentUser;
import uk.ac.kingston.ims.common.security.Roles;
import uk.ac.kingston.ims.patient.client.BillingAccountResponse;
import uk.ac.kingston.ims.patient.client.BillingClient;
import uk.ac.kingston.ims.patient.client.DiagnosisClient;
import uk.ac.kingston.ims.patient.client.DiagnosticReportResponse;
import uk.ac.kingston.ims.patient.client.WorkflowClient;
import uk.ac.kingston.ims.patient.client.WorkflowTaskResponse;
import uk.ac.kingston.ims.patient.domain.Patient;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

/** Implementation of {@link PatientHistoryService} (API Composition pattern). */
@Service
public class PatientHistoryServiceImpl implements PatientHistoryService {

    static final String WORKFLOW_SOURCE = "workflow-service";
    static final String DIAGNOSIS_SOURCE = "diagnosis-service";
    static final String BILLING_SOURCE = "billing-service";
    private static final String ORDER_ASC = "asc";

    private static final Logger log = LoggerFactory.getLogger(PatientHistoryServiceImpl.class);

    private final PatientService patientService;
    private final WorkflowClient workflowClient;
    private final DiagnosisClient diagnosisClient;
    private final BillingClient billingClient;
    private final ExecutorService historyExecutor;
    private final Duration callTimeout;

    /**
     * @param patientService  ownership check, patient lookup and READ audit
     * @param workflowClient  HTTP client to workflow-service
     * @param diagnosisClient HTTP client to diagnosis-service
     * @param billingClient   HTTP client to billing-service
     * @param historyExecutor runs the three calls in parallel
     * @param callTimeout     longest wait for each call ({@code ims.history.call-timeout})
     */
    public PatientHistoryServiceImpl(PatientService patientService, WorkflowClient workflowClient,
                                     DiagnosisClient diagnosisClient, BillingClient billingClient,
                                     @Qualifier("historyExecutor") ExecutorService historyExecutor,
                                     @Value("${ims.history.call-timeout:3s}") Duration callTimeout) {
        this.patientService = patientService;
        this.workflowClient = workflowClient;
        this.diagnosisClient = diagnosisClient;
        this.billingClient = billingClient;
        this.historyExecutor = historyExecutor;
        this.callTimeout = callTimeout;
    }

    @Override
    public PatientHistory getHistory(long patientId, boolean oldestFirst) {
        AuthenticatedUser caller = CurrentUser.get();
        Patient patient = patientService.getPatient(patientId); // Traces: FR4 (ownership, 404, READ audit)

        // Fig. 6: the three calls start together; total time is the slowest call, not the sum
        CompletableFuture<List<WorkflowTaskResponse>> tasksCall =
                callAsync(() -> workflowClient.getTasks(patientId, ORDER_ASC));
        CompletableFuture<List<DiagnosticReportResponse>> reportsCall =
                callAsync(() -> diagnosisClient.getReports(patientId));
        boolean chargesVisible = !Roles.RADIOLOGIST.equals(caller.role()); // billing does not serve radiologists
        CompletableFuture<BillingAccountResponse> accountCall =
                chargesVisible ? callAsync(() -> billingClient.getAccount(patientId)) : null;

        List<String> warnings = new ArrayList<>();
        List<WorkflowTaskResponse> tasks = await(tasksCall, WORKFLOW_SOURCE, "tasks", patientId, warnings);
        List<DiagnosticReportResponse> reports = await(reportsCall, DIAGNOSIS_SOURCE, "reports", patientId,
                warnings);
        BillingAccountResponse account = accountCall == null ? null
                : await(accountCall, BILLING_SOURCE, "charges and total", patientId, warnings);

        List<HistoryEntry> entries = merge(tasks, reports, account, oldestFirst);
        long unchargedTasks = countUncharged(tasks, account);
        if (unchargedTasks > 0) { // Traces: FR10 - charges arrive by event, so the total may still be rising
            warnings.add(unchargedTasks + " recorded task(s) not charged yet; the total may still rise");
        }
        BigDecimal totalCost = account == null ? null : account.totalCost();
        boolean partial = !warnings.isEmpty(); // Traces: FR12 (partial result, CWK1 S5)
        log.info("History built patientId={} entries={} partial={}", patientId, entries.size(), partial);
        return new PatientHistory(patient, entries, totalCost, partial, List.copyOf(warnings));
    }

    /**
     * Merges the three sources. A task carries the amount charged for it; a
     * charge whose task is missing (workflow unavailable) becomes its own entry.
     */
    static List<HistoryEntry> merge(List<WorkflowTaskResponse> tasks, List<DiagnosticReportResponse> reports,
                                    BillingAccountResponse account, boolean oldestFirst) {
        Map<Long, BigDecimal> amountByTaskId = new HashMap<>();
        if (account != null && account.charges() != null) {
            account.charges().forEach(charge -> amountByTaskId.put(charge.taskId(), charge.amount()));
        }
        List<HistoryEntry> entries = new ArrayList<>();
        Set<Long> shownTaskIds = new HashSet<>();
        if (tasks != null) {
            for (WorkflowTaskResponse task : tasks) {
                entries.add(new HistoryEntry(task.timestamp(), task.taskType(), describe(task), task.imageId(),
                        task.id(), task.reportId(), amountByTaskId.get(task.id())));
                shownTaskIds.add(task.id());
            }
        }
        if (reports != null) {
            for (DiagnosticReportResponse report : reports) {
                boolean confirmed = report.confirmedAt() != null;
                entries.add(new HistoryEntry(confirmed ? report.confirmedAt() : report.createdAt(),
                        HistoryEntry.TYPE_REPORT, "Diagnostic report " + report.id() + " " + report.status()
                        + ": " + report.diagnosis(), report.imageId(), null, report.id(), null));
            }
        }
        if (account != null && account.charges() != null) {
            for (BillingAccountResponse.Charge charge : account.charges()) {
                if (!shownTaskIds.contains(charge.taskId())) {
                    entries.add(new HistoryEntry(charge.createdAt(), HistoryEntry.TYPE_CHARGE,
                            "Charge for " + charge.taskType() + modalitySuffix(charge.modality()), null,
                            charge.taskId(), null, charge.amount()));
                }
            }
        }
        Comparator<HistoryEntry> byTime = Comparator.comparing(HistoryEntry::timestamp);
        entries.sort(oldestFirst ? byTime : byTime.reversed()); // Traces: FR12 (date ordered)
        return entries;
    }

    /**
     * Tasks that billing has not charged yet. Charges follow tasks through
     * events (ADR-P4), so for a short time, or while billing or the broker is
     * down, a total can lag behind the tasks.
     *
     * @return 0 when either source is missing (that case is already a warning)
     */
    static long countUncharged(List<WorkflowTaskResponse> tasks, BillingAccountResponse account) {
        if (tasks == null || account == null || account.charges() == null) {
            return 0;
        }
        Set<Long> chargedTaskIds = new HashSet<>();
        account.charges().forEach(charge -> chargedTaskIds.add(charge.taskId()));
        return tasks.stream().filter(task -> !chargedTaskIds.contains(task.id())).count();
    }

    private static String describe(WorkflowTaskResponse task) {
        String modality = task.modality() == null ? "" : task.modality() + " ";
        return switch (task.taskType()) {
            case "IMAGE_UPLOAD" -> modality + "image uploaded";
            case "IMAGE_REVIEW" -> modality + "image reviewed, report " + task.reportId() + " drafted";
            case "REPORT_CONFIRMATION" -> "Report " + task.reportId() + " confirmed by doctor";
            case "CONSULTATION" -> "Consultation";
            default -> task.taskType();
        };
    }

    private static String modalitySuffix(String modality) {
        return modality == null ? "" : " (" + modality + ")";
    }

    /** Runs a call on the executor with the caller's security context (token relay) and correlation ID. */
    private <T> CompletableFuture<T> callAsync(Supplier<T> call) {
        SecurityContext securityContext = SecurityContextHolder.getContext();
        Map<String, String> logContext = MDC.getCopyOfContextMap();
        return CompletableFuture.supplyAsync(() -> {
            SecurityContextHolder.setContext(securityContext);
            if (logContext != null) {
                MDC.setContextMap(logContext);
            }
            try {
                return call.get();
            } finally {
                SecurityContextHolder.clearContext();
                MDC.clear();
            }
        }, historyExecutor);
    }

    /** Waits for one call; on failure or timeout records a warning and returns null. */
    private <T> T await(CompletableFuture<T> call, String source, String what, long patientId,
                        List<String> warnings) {
        try {
            return call.get(callTimeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException slow) {
            call.cancel(true);
            log.warn("History source timed out source={} patientId={}", source, patientId);
            warnings.add(source + " did not answer in time; " + what + " are not shown");
        } catch (ExecutionException failure) {
            log.warn("History source failed source={} patientId={} reason={}", source, patientId,
                    failure.getCause() == null ? failure.getMessage() : failure.getCause().getClass().getSimpleName());
            warnings.add(source + " is unavailable; " + what + " are not shown");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            warnings.add(source + " was interrupted; " + what + " are not shown");
        }
        return null;
    }
}
