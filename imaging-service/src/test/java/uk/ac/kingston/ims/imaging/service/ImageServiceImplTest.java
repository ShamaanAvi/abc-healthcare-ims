/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service (tests)
 *  File       : ImageServiceImplTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests of ImageServiceImpl with mocks: the CWK1 Fig. 4
 *               order (validate, check patient, store, save, publish),
 *               inactive patient, patient-service outage, storage clean-up
 *               when saving fails, and the ownership rule on reads.
 *  Design ref : CWK1 Fig. 4, TRD 7.6
 *  Traces to  : FR4, FR5, FR7, FR13, FR15
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.transaction.support.TransactionOperations;
import uk.ac.kingston.ims.common.audit.AuditPublisher;
import uk.ac.kingston.ims.common.audit.PatientAccessGuard;
import uk.ac.kingston.ims.common.error.DownstreamServiceException;
import uk.ac.kingston.ims.common.error.ForbiddenException;
import uk.ac.kingston.ims.common.error.NotFoundException;
import uk.ac.kingston.ims.common.events.AuditAction;
import uk.ac.kingston.ims.common.events.AuditEvent;
import uk.ac.kingston.ims.common.events.ImageUploadedEvent;
import uk.ac.kingston.ims.common.security.AuthenticatedUser;
import uk.ac.kingston.ims.common.security.Roles;
import uk.ac.kingston.ims.imaging.client.PatientClient;
import uk.ac.kingston.ims.imaging.client.PatientExistsResponse;
import uk.ac.kingston.ims.imaging.domain.DiseaseCategory;
import uk.ac.kingston.ims.imaging.domain.ImageModality;
import uk.ac.kingston.ims.imaging.domain.MedicalImage;
import uk.ac.kingston.ims.imaging.messaging.ImageEventPublisher;
import uk.ac.kingston.ims.imaging.repository.MedicalImageRepository;
import uk.ac.kingston.ims.imaging.storage.ImageStorage;
import uk.ac.kingston.ims.imaging.support.TestImages;
import uk.ac.kingston.ims.imaging.support.TestTokens;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ImageServiceImplTest {

    private final MedicalImageRepository repository = mock(MedicalImageRepository.class);
    private final ImageStorage storage = mock(ImageStorage.class);
    private final PatientClient patientClient = mock(PatientClient.class);
    private final ImageEventPublisher eventPublisher = mock(ImageEventPublisher.class);
    private final AuditPublisher auditPublisher = mock(AuditPublisher.class);

    private ImageServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ImageServiceImpl(repository, storage, patientClient, eventPublisher, new ImageFileValidator(),
                new PatientAccessGuard(auditPublisher, "imaging-service"), auditPublisher,
                TransactionOperations.withoutTransaction());
        TestTokens.signIn(new AuthenticatedUser(3L, "raj.radiologist", Roles.RADIOLOGIST, 500001L));
        when(repository.save(any(MedicalImage.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(patientClient.exists(100000L)).thenReturn(new PatientExistsResponse(true, true));
    }

    @AfterEach
    void tearDown() {
        TestTokens.signOut();
    }

    private static ImageUpload ctUpload(long patientId) {
        byte[] png = TestImages.png();
        return new ImageUpload(new ByteArrayResource(png), "C:\\scans\\ct.png", "image/png", png.length, patientId,
                ImageModality.CT, DiseaseCategory.LUNG_CANCER, " Chest ");
    }

    private static MedicalImage storedImage(long patientId) {
        return MedicalImage.withId(UUID.randomUUID(), patientId, ImageModality.XRAY, DiseaseCategory.FRACTURE,
                "Arm", "x.png", "image/png", 10, 500001L, Instant.parse("2026-12-01T09:00:00Z"));
    }

    @Test
    void upload_followsFig4Order_andPublishesImageUploaded() {
        MedicalImage image = service.upload(ctUpload(100000L));

        InOrder order = inOrder(patientClient, storage, repository, eventPublisher);
        order.verify(patientClient).exists(100000L);
        order.verify(storage).store(eq(image.getStorageKey()), any(), eq(64L), eq("image/png"));
        order.verify(repository).save(image);
        ArgumentCaptor<ImageUploadedEvent> event = ArgumentCaptor.forClass(ImageUploadedEvent.class);
        order.verify(eventPublisher).publishImageUploaded(event.capture());

        assertThat(event.getValue().imageId()).isEqualTo(image.getId());
        assertThat(event.getValue().modality()).isEqualTo("CT");
        assertThat(event.getValue().uploadedBy()).isEqualTo(500001L);
        assertThat(image.getOriginalFilename()).isEqualTo("ct.png"); // path stripped
        assertThat(image.getBodyPart()).isEqualTo("Chest");
        ArgumentCaptor<AuditEvent> audit = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditPublisher).publish(audit.capture());
        assertThat(audit.getValue().action()).isEqualTo(AuditAction.CREATE.name());
    }

    @Test
    void upload_inactivePatient_is404_andNothingStored() {
        when(patientClient.exists(100009L)).thenReturn(new PatientExistsResponse(true, false));

        assertThatThrownBy(() -> service.upload(ctUpload(100009L))).isInstanceOf(NotFoundException.class);
        verify(storage, never()).store(anyString(), any(), anyLong(), anyString());
        verify(eventPublisher, never()).publishImageUploaded(any());
    }

    @Test
    void upload_patientServiceDown_is502() {
        when(patientClient.exists(anyLong())).thenThrow(new ResourceAccessException("down"));

        assertThatThrownBy(() -> service.upload(ctUpload(100000L)))
                .isInstanceOf(DownstreamServiceException.class);
        verify(storage, never()).store(anyString(), any(), anyLong(), anyString());
    }

    @Test
    void upload_saveFails_deletesStoredFile_andPublishesNothing() {
        when(repository.save(any(MedicalImage.class))).thenThrow(new IllegalStateException("db down"));

        assertThatThrownBy(() -> service.upload(ctUpload(100000L))).isInstanceOf(IllegalStateException.class);

        ArgumentCaptor<String> storedKey = ArgumentCaptor.forClass(String.class);
        verify(storage).store(storedKey.capture(), any(), anyLong(), anyString());
        verify(storage).delete(storedKey.getValue());
        verify(eventPublisher, never()).publishImageUploaded(any());
    }

    @Test
    void getImage_otherPatientsImage_isForbiddenAndAuditedDenied() {
        TestTokens.signIn(new AuthenticatedUser(10L, "paul.patient", Roles.PATIENT, 100000L));
        MedicalImage priyasImage = storedImage(100001L);
        when(repository.findById(priyasImage.getId())).thenReturn(Optional.of(priyasImage));

        assertThatThrownBy(() -> service.getImage(priyasImage.getId())).isInstanceOf(ForbiddenException.class);

        ArgumentCaptor<AuditEvent> audit = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditPublisher).publish(audit.capture());
        assertThat(audit.getValue().outcome()).isEqualTo(AuditEvent.OUTCOME_DENIED);
        assertThat(audit.getValue().resourceId()).isEqualTo(priyasImage.getId().toString());
    }

    @Test
    @SuppressWarnings("unchecked")
    void listImages_patientWithoutFilter_isRestrictedToOwnImages() {
        TestTokens.signIn(new AuthenticatedUser(10L, "paul.patient", Roles.PATIENT, 100000L));
        when(repository.findAll(any(Specification.class), any(PageRequest.class))).thenReturn(Page.empty());

        service.listImages(new ImageFilter(null, null, null, null, null), PageRequest.of(0, 20));

        ArgumentCaptor<AuditEvent> audit = ArgumentCaptor.forClass(AuditEvent.class);
        verify(auditPublisher).publish(audit.capture());
        assertThat(audit.getValue().patientId()).isEqualTo(100000L);
        assertThat(audit.getValue().action()).isEqualTo(AuditAction.READ.name());
    }

    @Test
    @SuppressWarnings("unchecked")
    void listImages_staffWithoutPatientFilter_auditsEachPatientInThePage() {
        TestTokens.signIn(new AuthenticatedUser(2L, "dana.doctor", Roles.DOCTOR, 500000L));
        when(repository.findAll(any(Specification.class), any(PageRequest.class))).thenReturn(new PageImpl<>(
                List.of(storedImage(100001L), storedImage(100002L), storedImage(100001L))));

        service.listImages(new ImageFilter(null, null, null, null, null), PageRequest.of(0, 20));

        verify(auditPublisher).publishAll(argThat(events -> events.size() == 2
                && events.stream().allMatch(event -> "READ".equals(event.action()) && "query".equals(event.resourceId()))));
        verify(auditPublisher, never()).publish(any());
    }

    @Test
    void listImages_patientFilteringOnAnotherPatient_isForbidden() {
        TestTokens.signIn(new AuthenticatedUser(10L, "paul.patient", Roles.PATIENT, 100000L));

        assertThatThrownBy(() -> service.listImages(new ImageFilter(100001L, null, null, null, null),
                PageRequest.of(0, 20))).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void safeFilename_keepsOnlyPrintableBaseName() {
        assertThat(ImageServiceImpl.safeFilename("../../etc/passwd")).isEqualTo("passwd");
        assertThat(ImageServiceImpl.safeFilename("a\"b\u0007.png")).isEqualTo("a_b_.png");
        assertThat(ImageServiceImpl.safeFilename("")).isNull();
    }
}
