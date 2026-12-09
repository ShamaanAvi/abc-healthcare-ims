/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : staff-service
 *  File       : MedicalStaffRepository.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Spring Data repository for MedicalStaff; type filters use
 *               JPQL TYPE() on the single-table hierarchy.
 *  Design ref : TRD 7.5
 *  Traces to  : FR3, FR11
 * ============================================================================
 */
package uk.ac.kingston.ims.staff.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import uk.ac.kingston.ims.staff.domain.MedicalStaff;
import uk.ac.kingston.ims.staff.domain.StaffStatus;

import java.util.Optional;

/** Repository pattern: persistence of {@link MedicalStaff} (doctors and radiologists). */
public interface MedicalStaffRepository extends JpaRepository<MedicalStaff, Long> {

    /**
     * @param status   ACTIVE for normal lists
     * @param pageable page and sort
     * @return one page of staff of any type
     */
    Page<MedicalStaff> findByStatus(StaffStatus status, Pageable pageable);

    /**
     * @param status     ACTIVE for normal lists
     * @param staffClass {@code Doctor.class} or {@code Radiologist.class}
     * @param pageable   page and sort
     * @return one page of staff of that subclass
     */
    @Query("select s from MedicalStaff s where s.status = :status and type(s) = :staffClass")
    Page<MedicalStaff> findByStatusAndType(@Param("status") StaffStatus status,
                                           @Param("staffClass") Class<? extends MedicalStaff> staffClass,
                                           Pageable pageable);

    /**
     * @param status     ACTIVE for counts
     * @param staffClass subclass to count
     * @return number of matching staff
     */
    @Query("select count(s) from MedicalStaff s where s.status = :status and type(s) = :staffClass")
    long countByStatusAndType(@Param("status") StaffStatus status,
                              @Param("staffClass") Class<? extends MedicalStaff> staffClass);

    /**
     * @param id     staff ID
     * @param status required status
     * @return the staff member if they have that status
     */
    Optional<MedicalStaff> findByIdAndStatus(Long id, StaffStatus status);

    /**
     * @param registrationNumber professional registration number
     * @return {@code true} if already registered
     */
    boolean existsByRegistrationNumber(String registrationNumber);
}
