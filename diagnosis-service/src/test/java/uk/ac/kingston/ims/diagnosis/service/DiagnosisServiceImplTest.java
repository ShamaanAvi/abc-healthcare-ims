/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : diagnosis-service (tests)
 *  File       : DiagnosisServiceImplTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests of the report rules with mocks: patient and
 *               modality come from imaging, one report per image, author-only
 *               revision, event contents, patient views of reports.
 *  Design ref : TRD 7.8, TRD 15
 *  Traces to  : FR4, FR7, FR8, FR9
 * ============================================================================
 */
package uk.ac.kingston.ims.diagnosis.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.transaction.support.TransactionOperations;
import uk.ac.kingston.ims.common.audit.AuditPublisher;
import uk.ac.kingston.ims.common.audit.PatientAccessGuard;
import uk.ac.kingston.ims.common.error.ConflictException;
import uk.ac.kingston.ims.common.error.DownstreamServiceException;
import uk.ac.kingston.ims.common.error.ForbiddenException;
import uk.ac.kingston.ims.common.error.NotFoundException;
import uk.ac.kingston.ims.common.events.ReportConfirmedEvent;
import uk.ac.kingston.ims.common.events.ReportDraftedEvent;
import uk.ac.kingston.ims.common.security.AuthenticatedUser;
import uk.ac.kingston.ims.common.security.Roles;
import uk.ac.kingston.ims.diagnosis.client.ImageSummaryResponse;
import uk.ac.kingston.ims.diagnosis.client.ImagingClient;
import uk.ac.kingston.ims.diagnosis.domain.DiagnosticReport;
import uk.ac.kingston.ims.diagnosis.domain.ReportStatus;
import uk.ac.kingston.ims.diagnosis.messaging.ReportEventPublisher;
import uk.ac.kingston.ims.diagnosis.repository.DiagnosticReportRepository;
import uk.ac.kingston.ims.diagnosis.support.TestTokens;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DiagnosisServiceImplTest {

    private static final UUID IMAGE_ID = UUID.fromString("00000000-0000-4000-8000-000000000102");
    private static final AuthenticatedUser RAJ = new AuthenticatedUser(3L, "raj.radiologist", Roles.RADIOLOGIST, 500001L);
    private static final AuthenticatedUser DANA = new AuthenticatedUser(2L, "dana.doctor", Roles.DOCTOR, 500000L);
    private static final AuthenticatedUser PAUL = new AuthenticatedUser(10L, "paul.patient", Roles.PATIENT, 100000L);

    private final DiagnosticReportRepository repository = mock(DiagnosticReportRepository.class);
    private final ImagingClient imagingClient = mock(ImagingClient.class);
    private final ReportEventPublisher eventPublisher = mock(ReportEventPublisher.class);
    private final AuditPublisher auditPublisher = mock(AuditPublisher.class);

    private DiagnosisServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new DiagnosisServiceImpl(repository, imagingClient, eventPublisher,
                new PatientAccessGuard(auditPublisher, "diagnosis-service"), auditPublisher,
                TransactionOperations.withoutTransaction());
        when(repository.save(any(DiagnosticReport.class))).thenAnswer(invocation -> withId(invocation.getArgument(0)));
        when(repository.saveAndFlush(any(DiagnosticReport.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @AfterEach
    void tearDown() {
        TestTokens.signOut();
    }

    private static DiagnosticReport withId(DiagnosticReport report) {
        ReflectionTestUtils.setField(report, "id", 7L);
        return report;
    }

    private static DiagnosticReport storedDraft() {
        return withId(DiagnosticReport.draft(100000L, IMAGE_ID, "CT", 500001L, "f", "d"));
    }

    @Test
    void draftTakesPatientAndModalityFromImageAndAnnouncesIt() {
        TestTokens.signIn(RAJ);
        when(imagingClient.getImage(IMAGE_ID)).thenReturn(new ImageSummaryResponse(IMAGE_ID, 100000L, "CT"));

        DiagnosticReport report = service.draftReport(IMAGE_ID, " Synthetic findings ", "Synthetic diagnosis");

        assertThat(report.getPatientId()).isEqualTo(100000L);
        assertThat(report.getModality()).isEqualTo("CT");
        assertThat(report.getRadiologistId()).isEqualTo(500001L);
        assertThat(report.getFindings()).isEqualTo("Synthetic findings");
        ArgumentCaptor<ReportDraftedEvent> event = ArgumentCaptor.forClass(ReportDraftedEvent.class);
        verify(eventPublisher).publishReportDrafted(event.capture());
        assertThat(event.getValue().reportId()).isEqualTo(7L);
        assertThat(event.getValue().modality()).isEqualTo("CT");
        assertThat(event.getValue().radiologistId()).isEqualTo(500001L);
    }

    @Test
    void secondReportForSameImageIsConflict() {
        TestTokens.signIn(RAJ);
        when(repository.existsByImageId(IMAGE_ID)).thenReturn(true);

        assertThatThrownBy(() -> service.draftReport(IMAGE_ID, "f", "d")).isInstanceOf(ConflictException.class);
        verifyNoInteractions(imagingClient, eventPublisher);
    }

    @Test
    void unknownImageIsNotFound() {
        TestTokens.signIn(RAJ);
        when(imagingClient.getImage(IMAGE_ID)).thenThrow(
                HttpClientErrorException.create(HttpStatus.NOT_FOUND, "Not Found", null, null, null));

        assertThatThrownBy(() -> service.draftReport(IMAGE_ID, "f", "d")).isInstanceOf(NotFoundException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void imagingDownIsBadGateway() {
        TestTokens.signIn(RAJ);
        when(imagingClient.getImage(IMAGE_ID)).thenThrow(new ResourceAccessException("timeout"));

        assertThatThrownBy(() -> service.draftReport(IMAGE_ID, "f", "d"))
                .isInstanceOf(DownstreamServiceException.class);
    }

    @Test
    void onlyTheAuthorMayRevise() {
        TestTokens.signIn(new AuthenticatedUser(4L, "other.radiologist", Roles.RADIOLOGIST, 500009L));
        when(repository.findById(7L)).thenReturn(Optional.of(storedDraft()));

        assertThatThrownBy(() -> service.reviseReport(7L, "x", "y")).isInstanceOf(ForbiddenException.class);
        verify(auditPublisher).publish(argThat(event -> "DENIED".equals(event.action())
                && "7".equals(event.resourceId()) && Long.valueOf(100000L).equals(event.patientId())
                && Long.valueOf(4L).equals(event.actorId())));
    }

    @Test
    void confirmAnnouncesReportConfirmed() {
        TestTokens.signIn(DANA);
        when(repository.findById(7L)).thenReturn(Optional.of(storedDraft()));

        DiagnosticReport report = service.confirmReport(7L);

        assertThat(report.getStatus()).isEqualTo(ReportStatus.CONFIRMED);
        assertThat(report.getConfirmedBy()).isEqualTo(500000L);
        ArgumentCaptor<ReportConfirmedEvent> event = ArgumentCaptor.forClass(ReportConfirmedEvent.class);
        verify(eventPublisher).publishReportConfirmed(event.capture());
        assertThat(event.getValue().doctorId()).isEqualTo(500000L);
        assertThat(event.getValue().imageId()).isEqualTo(IMAGE_ID);
    }

    @Test
    void confirmingTwiceIsConflictAndPublishesNothingMore() {
        TestTokens.signIn(DANA);
        DiagnosticReport report = storedDraft();
        report.confirm(500000L);
        when(repository.findById(7L)).thenReturn(Optional.of(report));

        assertThatThrownBy(() -> service.confirmReport(7L))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Report already confirmed");
        verifyNoInteractions(eventPublisher);
    }

    @Test
    void patientListIsOwnConfirmedOnly() {
        TestTokens.signIn(PAUL);
        when(repository.findByPatientIdAndStatusOrderByCreatedAtDesc(100000L, ReportStatus.CONFIRMED))
                .thenReturn(List.of());

        service.listReports(null, null);

        verify(repository).findByPatientIdAndStatusOrderByCreatedAtDesc(100000L, ReportStatus.CONFIRMED);
        assertThat(service.listReports(null, ReportStatus.DRAFT)).isEmpty();
    }

    @Test
    void staffListAcrossPatientsIsAuditedOncePerPatient() {
        TestTokens.signIn(DANA);
        DiagnosticReport other = DiagnosticReport.draft(100002L, UUID.randomUUID(), "MRI", 500001L, "f", "d");
        when(repository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(storedDraft(), other, storedDraft()));

        service.listReports(null, null);

        verify(auditPublisher).publishAll(argThat(events -> events.size() == 2
                && events.stream().allMatch(event -> "READ".equals(event.action()) && "query".equals(event.resourceId()))
                && events.stream().map(event -> event.patientId()).toList().equals(List.of(100000L, 100002L))));
    }

    @Test
    void pendingListIsAuditedPerPatient() {
        TestTokens.signIn(DANA);
        when(repository.findByStatusOrderByCreatedAtAsc(ReportStatus.DRAFT)).thenReturn(List.of(storedDraft()));

        service.pendingReports();

        verify(auditPublisher).publishAll(argThat(events -> events.size() == 1
                && "pending".equals(events.get(0).resourceId())
                && Long.valueOf(100000L).equals(events.get(0).patientId())));
    }

    @Test
    void patientCannotSeeOwnDraft() {
        TestTokens.signIn(PAUL);
        when(repository.findById(7L)).thenReturn(Optional.of(storedDraft()));

        assertThatThrownBy(() -> service.getReport(7L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void patientCannotSeeAnotherPatientsReport() {
        TestTokens.signIn(new AuthenticatedUser(11L, "other.patient", Roles.PATIENT, 100005L));
        when(repository.findById(7L)).thenReturn(Optional.of(storedDraft()));

        assertThatThrownBy(() -> service.getReport(7L)).isInstanceOf(ForbiddenException.class);
    }
}
