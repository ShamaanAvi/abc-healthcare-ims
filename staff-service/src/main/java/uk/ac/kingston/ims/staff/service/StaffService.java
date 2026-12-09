/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : staff-service
 *  File       : StaffService.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Business interface of the staff service: register, read,
 *               list, update, deactivate and count doctors and radiologists.
 *  Design ref : CWK1 Fig. 3, TRD 7.5
 *  Traces to  : FR3, FR11
 * ============================================================================
 */
package uk.ac.kingston.ims.staff.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import uk.ac.kingston.ims.staff.api.CreateStaffRequest;
import uk.ac.kingston.ims.staff.api.UpdateStaffRequest;
import uk.ac.kingston.ims.staff.domain.MedicalStaff;
import uk.ac.kingston.ims.staff.domain.StaffType;

/** Program to this interface; {@link StaffServiceImpl} is the implementation. */
public interface StaffService {

    /**
     * Registers a doctor or radiologist and creates their login (role = staff type).
     * If the login cannot be created the staff row is deleted again.
     *
     * @param request staff details and login
     * @return the saved staff member (ID &gt;= 500000)
     * @throws uk.ac.kingston.ims.common.error.ConflictException           duplicate registration number or username
     * @throws uk.ac.kingston.ims.common.error.DownstreamServiceException if auth-service fails (502)
     */
    MedicalStaff createStaff(CreateStaffRequest request);

    /**
     * @param staffId staff ID
     * @return the active staff member
     * @throws uk.ac.kingston.ims.common.error.NotFoundException if none is active with that ID
     */
    MedicalStaff getStaff(long staffId);

    /**
     * @param staffType filter, or {@code null} for all types
     * @param pageable  page, size and sort
     * @return one page of active staff
     */
    Page<MedicalStaff> listStaff(StaffType staffType, Pageable pageable);

    /**
     * @param staffId staff ID
     * @param request new details
     * @return the updated staff member
     * @throws uk.ac.kingston.ims.common.error.NotFoundException if none is active with that ID
     */
    MedicalStaff updateStaff(long staffId, UpdateStaffRequest request);

    /**
     * Disables the login, then marks the record INACTIVE.
     *
     * @param staffId staff ID
     * @throws uk.ac.kingston.ims.common.error.NotFoundException           if none is active with that ID
     * @throws uk.ac.kingston.ims.common.error.DownstreamServiceException if the login cannot be disabled
     */
    void deactivateStaff(long staffId);

    /**
     * @return active doctor and radiologist counts (FR11)
     */
    StaffCount countStaff();
}
