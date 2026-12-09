/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : AddressRequest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Address part of the create/update patient requests.
 *  Design ref : CWK1 Fig. 3 (Address), TRD 7.4
 *  Traces to  : FR1
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * @param line1    first address line
 * @param city     town or city
 * @param postcode postal code
 * @param country  country
 */
public record AddressRequest(
        @NotBlank(message = "address line1 is required") @Size(max = 120) String line1,
        @NotBlank(message = "city is required") @Size(max = 60) String city,
        @NotBlank(message = "postcode is required") @Size(max = 10) String postcode,
        @NotBlank(message = "country is required") @Size(max = 60) String country) {
}
