/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : staff-service
 *  File       : SeedStaffRunner.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Seeds the two synthetic demo staff: Dana (doctor, 500000)
 *               and Raj (radiologist, 500001), whose logins are seeded by
 *               auth-service. No real people.
 *  Design ref : TRD 7.5, PRD Section 9
 *  Traces to  : FR3, NFR6
 * ============================================================================
 */
package uk.ac.kingston.ims.staff.seed;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import uk.ac.kingston.ims.staff.domain.Doctor;
import uk.ac.kingston.ims.staff.domain.MedicalStaff;
import uk.ac.kingston.ims.staff.domain.Radiologist;
import uk.ac.kingston.ims.staff.repository.MedicalStaffRepository;

import java.util.List;

/**
 * Inserts the demo staff into an empty database. The sequence starts at
 * {@link MedicalStaff#STAFF_ID_START}, so Dana gets 500000 and Raj 500001.
 */
@Component
@ConditionalOnProperty(name = "ims.seed.enabled", havingValue = "true")
public class SeedStaffRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedStaffRunner.class);

    private final MedicalStaffRepository staffRepository;

    /**
     * @param staffRepository staff persistence
     */
    public SeedStaffRunner(MedicalStaffRepository staffRepository) {
        this.staffRepository = staffRepository;
    }

    /**
     * @param args application arguments (unused)
     */
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (staffRepository.count() > 0) {
            log.info("Seed skipped: medical_staff already has data");
            return;
        }
        List<MedicalStaff> demoStaff = List.of(
                new Doctor("Dana Demo-Doctor", null, null, "dana.doctor@example.test", null,
                        "GMC0000001", "Oncology", "Oncology"),
                new Radiologist("Raj Demo-Radiologist", null, null, "raj.radiologist@example.test", null,
                        "GMC0000002", "Radiology", "Thoracic imaging"));
        long expectedId = MedicalStaff.STAFF_ID_START;
        for (MedicalStaff staff : demoStaff) {
            MedicalStaff saved = staffRepository.save(staff);
            if (saved.getId() != expectedId) {
                log.warn("Seed staff got staffId={} but auth-service expects {}", saved.getId(), expectedId);
            }
            expectedId++;
        }
        log.info("Seeded {} demo staff from staffId={}", demoStaff.size(), MedicalStaff.STAFF_ID_START);
    }
}
