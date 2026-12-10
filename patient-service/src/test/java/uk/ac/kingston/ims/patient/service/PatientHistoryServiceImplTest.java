/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service (tests)
 *  File       : PatientHistoryServiceImplTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests of the history composition with mocked clients:
 *               merge order (asc/desc), charges joined to tasks, partial
 *               result when billing fails or a source is too slow, charge
 *               entries when workflow is down, the caller's identity on
 *               the worker threads, no billing call for radiologists.
 *  Design ref : CWK1 Fig. 6, CWK1 Section 3.4 (S5), TRD 7.4.1, TRD 15
 *  Traces to  : FR4, FR12, C-8
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.ResourceAccessException;
import uk.ac.kingston.ims.common.error.ForbiddenException;
import uk.ac.kingston.ims.common.security.AuthenticatedUser;
import uk.ac.kingston.ims.common.security.CurrentUser;
import uk.ac.kingston.ims.common.security.Roles;
import uk.ac.kingston.ims.patient.client.BillingAccountResponse;
import uk.ac.kingston.ims.patient.client.BillingClient;
import uk.ac.kingston.ims.patient.client.DiagnosisClient;
import uk.ac.kingston.ims.patient.client.DiagnosticReportResponse;
import uk.ac.kingston.ims.patient.client.WorkflowClient;
import uk.ac.kingston.ims.patient.client.WorkflowTaskResponse;
import uk.ac.kingston.ims.patient.domain.Address;
import uk.ac.kingston.ims.patient.domain.Patient;
import uk.ac.kingston.ims.patient.support.TestTokens;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PatientHistoryServiceImplTest {

    private static final long PAUL = 100000L;
    private static final UUID XRAY = UUID.fromString("00000000-0000-4000-8000-000000000101");
    private static final UUID CT = UUID.fromString("00000000-0000-4000-8000-000000000102");

    private final PatientService patientService = mock(PatientService.class);
    private final WorkflowClient workflowClient = mock(WorkflowClient.class);
    private final DiagnosisClient diagnosisClient = mock(DiagnosisClient.class);
    private final BillingClient billingClient = mock(BillingClient.class);
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    private PatientHistoryServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new PatientHistoryServiceImpl(patientService, workflowClient, diagnosisClient, billingClient,
                executor, Duration.ofMillis(500));
        TestTokens.signIn(new AuthenticatedUser(2L, "dana.doctor", Roles.DOCTOR, 500000L));
        Patient paul = new Patient("Paul Patient", new Address("1 Road", "Kingston", "KT1 1AA", "UK"),
                LocalDate.of(1980, 1, 1), "paul@example.test", null, null);
        ReflectionTestUtils.setField(paul, "id", PAUL);
        when(patientService.getPatient(PAUL)).thenReturn(paul);
        when(workflowClient.getTasks(PAUL, "asc")).thenReturn(List.of(
                task(1, XRAY, null, "IMAGE_UPLOAD", "XRAY", "2026-12-01T09:00:00Z"),
                task(2, XRAY, 1L, "IMAGE_REVIEW", "XRAY", "2026-12-01T11:00:00Z"),
                task(4, CT, null, "IMAGE_UPLOAD", "CT", "2026-12-02T10:30:00Z")));
        when(diagnosisClient.getReports(PAUL)).thenReturn(List.of(new DiagnosticReportResponse(1L, XRAY, "XRAY",
                "Synthetic diagnosis", "CONFIRMED", Instant.parse("2026-12-01T11:00:00Z"),
                Instant.parse("2026-12-01T15:00:00Z"))));
        when(billingClient.getAccount(PAUL)).thenReturn(new BillingAccountResponse(PAUL, List.of(
                charge(1, "IMAGE_UPLOAD", "XRAY", "20.00", "2026-12-01T09:00:00Z"),
                charge(2, "IMAGE_REVIEW", "XRAY", "80.00", "2026-12-01T11:00:00Z"),
                charge(4, "IMAGE_UPLOAD", "CT", "36.00", "2026-12-02T10:30:00Z")), new BigDecimal("136.00")));
    }

    @AfterEach
    void tearDown() {
        TestTokens.signOut();
        executor.shutdownNow();
    }

    private static WorkflowTaskResponse task(long id, UUID imageId, Long reportId, String type, String modality,
                                             String at) {
        return new WorkflowTaskResponse(id, imageId, reportId, type, modality, Instant.parse(at));
    }

    private static BillingAccountResponse.Charge charge(long taskId, String type, String modality, String amount,
                                                        String at) {
        return new BillingAccountResponse.Charge(taskId + 100, taskId, type, modality, new BigDecimal(amount),
                Instant.parse(at));
    }

    private static List<Instant> timestamps(PatientHistory history) {
        return history.entries().stream().map(HistoryEntry::timestamp).toList();
    }

    @Test
    void mergesNewestFirstByDefaultWithChargesOnTasks() {
        PatientHistory history = service.getHistory(PAUL, false);

        assertThat(history.partial()).isFalse();
        assertThat(history.warnings()).isEmpty();
        assertThat(history.entries()).hasSize(4); // 3 tasks + 1 report
        assertThat(timestamps(history)).isSortedAccordingTo((a, b) -> b.compareTo(a));
        assertThat(history.entries().getFirst().type()).isEqualTo("IMAGE_UPLOAD");
        assertThat(history.entries().getFirst().amount()).isEqualByComparingTo("36.00");
        assertThat(history.totalCost()).isEqualByComparingTo("136.00");
    }

    @Test
    void oldestFirstWhenAsked() {
        PatientHistory history = service.getHistory(PAUL, true);

        assertThat(timestamps(history)).isSorted();
        assertThat(history.entries()).extracting(HistoryEntry::type)
                .containsExactly("IMAGE_UPLOAD", "IMAGE_REVIEW", HistoryEntry.TYPE_REPORT, "IMAGE_UPLOAD");
        assertThat(history.entries().get(2).reportId()).isEqualTo(1L);
    }

    @Test
    void taskNotChargedYet_marksTheTotalAsNotFinal() {
        when(billingClient.getAccount(PAUL)).thenReturn(new BillingAccountResponse(PAUL, List.of(
                charge(1, "IMAGE_UPLOAD", "XRAY", "20.00", "2026-12-01T09:00:00Z"),
                charge(2, "IMAGE_REVIEW", "XRAY", "80.00", "2026-12-01T11:00:00Z")), new BigDecimal("100.00")));

        PatientHistory history = service.getHistory(PAUL, false);

        assertThat(history.partial()).isTrue(); // the CT upload's charge is still on its way (R03)
        assertThat(history.warnings()).singleElement().asString()
                .contains("1 recorded task(s) not charged yet");
        assertThat(history.totalCost()).isEqualByComparingTo("100.00");
    }

    @Test
    void billingDownGivesPartialResultNotAnError() {
        when(billingClient.getAccount(PAUL)).thenThrow(new ResourceAccessException("connection refused"));

        PatientHistory history = service.getHistory(PAUL, false);

        assertThat(history.partial()).isTrue();
        assertThat(history.warnings()).singleElement().asString().contains("billing-service");
        assertThat(history.totalCost()).isNull();
        assertThat(history.entries()).hasSize(4).allSatisfy(entry -> assertThat(entry.amount()).isNull());
    }

    @Test
    void slowSourceTimesOutAndOthersAreStillShown() {
        when(diagnosisClient.getReports(PAUL)).thenAnswer(invocation -> {
            Thread.sleep(3_000);
            return List.of();
        });

        long started = System.nanoTime();
        PatientHistory history = service.getHistory(PAUL, true);
        long elapsedMillis = (System.nanoTime() - started) / 1_000_000;

        assertThat(elapsedMillis).isLessThan(2_000); // did not wait for the slow call
        assertThat(history.partial()).isTrue();
        assertThat(history.warnings()).singleElement().asString().contains("diagnosis-service");
        assertThat(history.entries()).hasSize(3);
    }

    @Test
    void workflowDownStillShowsChargesAsEntries() {
        when(workflowClient.getTasks(anyLong(), anyString())).thenThrow(new ResourceAccessException("down"));

        PatientHistory history = service.getHistory(PAUL, true);

        assertThat(history.partial()).isTrue();
        assertThat(history.entries()).extracting(HistoryEntry::type).containsExactly(HistoryEntry.TYPE_CHARGE,
                HistoryEntry.TYPE_CHARGE, HistoryEntry.TYPE_REPORT, HistoryEntry.TYPE_CHARGE);
        assertThat(history.totalCost()).isEqualByComparingTo("136.00");
    }

    @Test
    void callsRunWithTheCallersIdentitySoTheTokenIsRelayed() {
        AtomicReference<String> roleOnWorkerThread = new AtomicReference<>();
        when(billingClient.getAccount(PAUL)).thenAnswer(invocation -> {
            roleOnWorkerThread.set(CurrentUser.get().role());
            return new BillingAccountResponse(PAUL, List.of(), BigDecimal.ZERO);
        });

        service.getHistory(PAUL, false);

        assertThat(roleOnWorkerThread.get()).isEqualTo(Roles.DOCTOR);
    }

    @Test
    void radiologistGetsHistoryWithoutCharges() {
        TestTokens.signIn(new AuthenticatedUser(3L, "raj.radiologist", Roles.RADIOLOGIST, 500001L));

        PatientHistory history = service.getHistory(PAUL, false);

        assertThat(history.partial()).isFalse();
        assertThat(history.totalCost()).isNull();
        verifyNoInteractions(billingClient);
    }

    @Test
    void ownershipIsCheckedBeforeAnyCall() {
        when(patientService.getPatient(100001L)).thenThrow(new ForbiddenException("Access to patient 100001 is not allowed"));

        assertThatThrownBy(() -> service.getHistory(100001L, false)).isInstanceOf(ForbiddenException.class);
        verifyNoInteractions(workflowClient, diagnosisClient, billingClient);
    }
}
