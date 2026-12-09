/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : diagnosis-service
 *  File       : SeedReportsRunner.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Seeds two reports for demo patient 100000 on the seeded
 *               images: the X-ray report CONFIRMED (report 1) and the CT
 *               report still DRAFT (report 2). Synthetic text only. No events
 *               are published (TRD 10: deterministic seeds); the workflow and
 *               billing seeds hold the matching tasks and charges.
 *  Design ref : TRD 7.8, TRD 10, PRD Section 9
 *  Traces to  : FR8, FR9, NFR6
 * ============================================================================
 */
package uk.ac.kingston.ims.diagnosis.seed;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import uk.ac.kingston.ims.diagnosis.domain.DiagnosticReport;
import uk.ac.kingston.ims.diagnosis.repository.DiagnosticReportRepository;

import java.time.Instant;
import java.util.UUID;

/** Seeds demo reports; switch off with {@code ims.seed.enabled=false}. */
@Component
@ConditionalOnProperty(name = "ims.seed.enabled", havingValue = "true")
public class SeedReportsRunner implements ApplicationRunner {

    /** Image IDs from the imaging seed. */
    public static final UUID XRAY_IMAGE_ID = UUID.fromString("00000000-0000-4000-8000-000000000101");
    public static final UUID CT_IMAGE_ID = UUID.fromString("00000000-0000-4000-8000-000000000102");
    public static final long PAUL_PATIENT_ID = 100000L;
    public static final long RAJ_RADIOLOGIST_STAFF_ID = 500001L;
    public static final long DANA_DOCTOR_STAFF_ID = 500000L;
    /** IDs the reports get on an empty database; the workflow seed refers to them. */
    public static final long XRAY_REPORT_ID = 1L;
    public static final long CT_REPORT_ID = 2L;

    private static final Logger log = LoggerFactory.getLogger(SeedReportsRunner.class);

    private final DiagnosticReportRepository reportRepository;

    /**
     * @param reportRepository report persistence
     */
    public SeedReportsRunner(DiagnosticReportRepository reportRepository) {
        this.reportRepository = reportRepository;
    }

    /**
     * Inserts the seed reports if, and only if, the table is empty.
     *
     * @param args application arguments (unused)
     */
    @Override
    public void run(ApplicationArguments args) {
        if (reportRepository.count() > 0) {
            log.info("Seed skipped: diagnostic_report already has data");
            return;
        }
        DiagnosticReport xrayReport = DiagnosticReport.draft(PAUL_PATIENT_ID, XRAY_IMAGE_ID, "XRAY",
                RAJ_RADIOLOGIST_STAFF_ID, "Synthetic demo findings: lungs clear, no acute abnormality.",
                "Synthetic demo diagnosis: normal chest X-ray.", Instant.parse("2026-12-01T11:00:00Z"));
        xrayReport.confirm(DANA_DOCTOR_STAFF_ID, Instant.parse("2026-12-01T15:00:00Z"));
        xrayReport = reportRepository.save(xrayReport);

        DiagnosticReport ctReport = reportRepository.save(DiagnosticReport.draft(PAUL_PATIENT_ID, CT_IMAGE_ID, "CT",
                RAJ_RADIOLOGIST_STAFF_ID, "Synthetic demo findings: small nodule in the right upper lobe.",
                "Synthetic demo diagnosis: nodule for follow-up.", Instant.parse("2026-12-02T13:00:00Z")));

        if (xrayReport.getId() != XRAY_REPORT_ID || ctReport.getId() != CT_REPORT_ID) {
            log.warn("Seed report IDs differ from the workflow seed: xrayReportId={} ctReportId={}",
                    xrayReport.getId(), ctReport.getId());
        }
        log.info("Seeded reports for patient {}: confirmed reportId={} draft reportId={}", PAUL_PATIENT_ID,
                xrayReport.getId(), ctReport.getId());
    }
}
