/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : staff-service
 *  File       : StaffMapper.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Converts between staff API records and MedicalStaff entities.
 *  Design ref : TRD 7.5
 *  Traces to  : FR3, FR11
 * ============================================================================
 */
package uk.ac.kingston.ims.staff.api;

import org.springframework.data.domain.Page;
import uk.ac.kingston.ims.common.web.PageResponse;
import uk.ac.kingston.ims.staff.domain.Address;
import uk.ac.kingston.ims.staff.domain.MedicalStaff;
import uk.ac.kingston.ims.staff.service.StaffCount;

/** Static mapping helpers; no state. */
public final class StaffMapper {

    private StaffMapper() {
        // static helpers only
    }

    /**
     * @param request address part of a request, may be null
     * @return the embeddable address, or null
     */
    public static Address toAddress(AddressRequest request) {
        if (request == null) {
            return null;
        }
        return new Address(request.line1(), request.city(), request.postcode(), request.country());
    }

    /**
     * Uses only the polymorphic methods, so it works for every subclass.
     *
     * @param staff entity
     * @return API representation
     */
    public static StaffResponse toResponse(MedicalStaff staff) {
        Address address = staff.getAddress();
        AddressResponse addressResponse = address == null ? null
                : new AddressResponse(address.getLine1(), address.getCity(), address.getPostcode(),
                        address.getCountry());
        return new StaffResponse(staff.getId(), staff.getStaffType().name(), staff.getFullName(), addressResponse,
                staff.getDateOfBirth(), staff.getEmail(), staff.getPhone(), staff.getRegistrationNumber(),
                staff.getDepartment(), staff.getSpecialisation(), staff.canConfirmReports(),
                staff.getStatus().name(), staff.getCreatedAt());
    }

    /**
     * @param page page of entities
     * @return page of API records
     */
    public static PageResponse<StaffResponse> toPageResponse(Page<MedicalStaff> page) {
        return PageResponse.of(page.getContent().stream().map(StaffMapper::toResponse).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements());
    }

    /**
     * @param count counts by type
     * @return API representation
     */
    public static StaffCountResponse toResponse(StaffCount count) {
        return new StaffCountResponse(count.doctors(), count.radiologists(), count.total());
    }
}
