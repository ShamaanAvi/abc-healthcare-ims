/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : staff-service
 *  File       : StaffFactory.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Factory method: builds a Doctor or Radiologist from a create
 *               request, selecting the subclass with a switch on StaffType.
 *  Design ref : CWK1 Fig. 3, TRD 7.5 (StaffFactory.create)
 *  Traces to  : FR3
 * ============================================================================
 */
package uk.ac.kingston.ims.staff.service;

import uk.ac.kingston.ims.common.error.ValidationException;
import uk.ac.kingston.ims.staff.api.CreateStaffRequest;
import uk.ac.kingston.ims.staff.api.StaffMapper;
import uk.ac.kingston.ims.staff.domain.Address;
import uk.ac.kingston.ims.staff.domain.Doctor;
import uk.ac.kingston.ims.staff.domain.MedicalStaff;
import uk.ac.kingston.ims.staff.domain.Radiologist;

/** Factory pattern: callers get a {@link MedicalStaff} without naming the subclass. */
public final class StaffFactory {

    private StaffFactory() {
        // static factory only
    }

    /**
     * @param request validated create request
     * @return a new, unsaved Doctor or Radiologist
     * @throws ValidationException if {@code staffType} is missing (400)
     */
    public static MedicalStaff create(CreateStaffRequest request) {
        if (request.staffType() == null) {
            throw new ValidationException("staffType is required");
        }
        Address address = StaffMapper.toAddress(request.address());
        return switch (request.staffType()) { // Traces: FR3 (selection on staff type)
            case DOCTOR -> new Doctor(request.fullName(), address, request.dateOfBirth(), request.email(),
                    request.phone(), request.registrationNumber(), request.department(), request.specialisation());
            case RADIOLOGIST -> new Radiologist(request.fullName(), address, request.dateOfBirth(), request.email(),
                    request.phone(), request.registrationNumber(), request.department(), request.specialisation());
        };
    }
}
