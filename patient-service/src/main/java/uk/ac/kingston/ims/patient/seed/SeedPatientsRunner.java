/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : SeedPatientsRunner.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Seeds three synthetic demo patients (IDs 100000 to 100002) whose logins are seeded by auth-service; no real patient data.
 *  Design ref : TRD 7.4, PRD Section 9
 *  Traces to  : FR1, NFR6
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.seed;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import uk.ac.kingston.ims.patient.domain.Address;
import uk.ac.kingston.ims.patient.domain.Patient;
import uk.ac.kingston.ims.patient.repository.PatientRepository;

import java.time.LocalDate;
import java.util.List;

/**
 * Inserts the demo patients into an empty database. The sequence starts at
 * {@link Patient#PATIENT_ID_START}, so the three rows get 100000, 100001 and
 * 100002, matching the logins seeded by auth-service. The data is synthetic.
 */
@Component
@ConditionalOnProperty(name = "ims.seed.enabled", havingValue = "true")
public class SeedPatientsRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedPatientsRunner.class);

    private final PatientRepository patientRepository;

    /**
     * @param patientRepository patient persistence
     */
    public SeedPatientsRunner(PatientRepository patientRepository) {
        this.patientRepository = patientRepository;
    }

    /**
     * @param args application arguments (unused)
     */
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (patientRepository.count() > 0) {
            log.info("Seed skipped: patient table already has data");
            return;
        }
        long expectedId = Patient.PATIENT_ID_START;
        for (Patient patient : demoPatients()) {
            Patient saved = patientRepository.save(patient);
            if (saved.getId() != expectedId) {
                log.warn("Seed patient got patientId={} but auth-service expects {}", saved.getId(), expectedId);
            }
            expectedId++;
        }
        log.info("Seeded 3 demo patients from patientId={}", Patient.PATIENT_ID_START);
    }

    private static List<Patient> demoPatients() {
        Patient paul = new Patient("Paul Demo-Patient", new Address("1 Example Road", "Kingston", "KT1 1AA", "UK"),
                LocalDate.of(1980, 4, 12), "paul.patient@example.test", "020 7946 0001", "9990000018");
        paul.addCondition("Asthma");
        Patient priya = new Patient("Priya Demo-Patient", new Address("2 Example Road", "Kingston", "KT1 1AB", "UK"),
                LocalDate.of(1992, 9, 3), "priya.patient@example.test", "020 7946 0002", "9990000026");
        Patient peter = new Patient("Peter Demo-Patient", new Address("3 Example Road", "Kingston", "KT1 1AC", "UK"),
                LocalDate.of(1965, 1, 27), "peter.patient@example.test", "020 7946 0003", "9990000034");
        peter.addCondition("Type 2 diabetes");
        peter.addCondition("Hypertension");
        return List.of(paul, priya, peter);
    }
}
