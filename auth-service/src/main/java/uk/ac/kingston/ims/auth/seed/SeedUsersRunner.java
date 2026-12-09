/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : auth-service
 *  File       : SeedUsersRunner.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Inserts the demo accounts from PRD Section 9 on first start
 *               (only when the table is empty), with fixed personIds so they
 *               line up with seeded patients 100000-100002 and staff
 *               500000-500001 in the other services.
 *               DEMO-ONLY passwords, documented in README.
 *  Design ref : PRD Section 9, TRD Section 10 (seeding)
 *  Traces to  : FR4, S-2
 * ============================================================================
 */
package uk.ac.kingston.ims.auth.seed;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import uk.ac.kingston.ims.auth.domain.Role;
import uk.ac.kingston.ims.auth.domain.UserAccount;
import uk.ac.kingston.ims.auth.repository.UserAccountRepository;

import java.util.List;

/** Seeds demo users; switch off with {@code ims.seed.enabled=false}. */
@Component
@ConditionalOnProperty(name = "ims.seed.enabled", havingValue = "true")
public class SeedUsersRunner implements ApplicationRunner {

    /** Fixed IDs shared with patient-service and staff-service seeds. */
    public static final long DANA_DOCTOR_STAFF_ID = 500000L;
    public static final long RAJ_RADIOLOGIST_STAFF_ID = 500001L;
    public static final long PAUL_PATIENT_ID = 100000L;
    public static final long PRIYA_PATIENT_ID = 100001L;
    public static final long PETER_PATIENT_ID = 100002L;

    private static final Logger log = LoggerFactory.getLogger(SeedUsersRunner.class);

    /** One demo account (DEMO-ONLY credentials, PRD Section 9). */
    private record SeedUser(String username, String password, Role role, Long personId) {
    }

    private static final List<SeedUser> SEED_USERS = List.of(
            new SeedUser("admin", "Admin@123", Role.ADMIN, null),
            new SeedUser("dana.doctor", "Doctor@123", Role.DOCTOR, DANA_DOCTOR_STAFF_ID),
            new SeedUser("raj.radiologist", "Radio@123", Role.RADIOLOGIST, RAJ_RADIOLOGIST_STAFF_ID),
            new SeedUser("paul.patient", "Patient@123", Role.PATIENT, PAUL_PATIENT_ID),
            new SeedUser("priya.patient", "Patient@123", Role.PATIENT, PRIYA_PATIENT_ID),
            new SeedUser("peter.patient", "Patient@123", Role.PATIENT, PETER_PATIENT_ID));

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;

    /**
     * @param userAccountRepository account persistence
     * @param passwordEncoder       BCrypt encoder
     */
    public SeedUsersRunner(UserAccountRepository userAccountRepository, PasswordEncoder passwordEncoder) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Inserts the seed accounts if, and only if, no accounts exist yet.
     *
     * @param args application arguments (unused)
     */
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userAccountRepository.count() > 0) {
            log.info("Seed skipped: user_account already has data");
            return;
        }
        for (SeedUser seedUser : SEED_USERS) {
            userAccountRepository.save(UserAccount.create(seedUser.username(),
                    passwordEncoder.encode(seedUser.password()), seedUser.role(), seedUser.personId()));
        }
        log.info("Seeded {} demo accounts", SEED_USERS.size());
    }
}
