/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : PatientMapper.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Converts between patient API records and the Patient entity.
 *  Design ref : TRD 7.4
 *  Traces to  : FR1, FR13
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.api;

import org.springframework.data.domain.Page;
import uk.ac.kingston.ims.common.web.PageResponse;
import uk.ac.kingston.ims.patient.domain.Address;
import uk.ac.kingston.ims.patient.domain.Patient;

import java.util.List;

/** Static mapping helpers; no state. */
public final class PatientMapper {

    private PatientMapper() {
        // static helpers only
    }

    /**
     * @param request create request
     * @return a new, unsaved ACTIVE patient with its conditions
     */
    public static Patient toEntity(CreatePatientRequest request) {
        Patient patient = new Patient(request.fullName(), toAddress(request.address()), request.dateOfBirth(),
                request.email(), request.phone(), request.nhsNumber());
        if (request.conditions() != null) {
            request.conditions().forEach(patient::addCondition);
        }
        return patient;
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
     * @param patient entity
     * @return API representation
     */
    public static PatientResponse toResponse(Patient patient) {
        Address address = patient.getAddress();
        AddressResponse addressResponse = address == null ? null
                : new AddressResponse(address.getLine1(), address.getCity(), address.getPostcode(),
                        address.getCountry());
        return new PatientResponse(patient.getId(), patient.getFullName(), addressResponse,
                patient.getDateOfBirth(), patient.getEmail(), patient.getPhone(), patient.getNhsNumber(),
                List.copyOf(patient.getConditions()), patient.getStatus().name(), patient.getCreatedAt());
    }

    /**
     * @param page page of entities
     * @return page of API records
     */
    public static PageResponse<PatientResponse> toPageResponse(Page<Patient> page) {
        return PageResponse.of(page.getContent().stream().map(PatientMapper::toResponse).toList(),
                page.getNumber(), page.getSize(), page.getTotalElements());
    }
}
