/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : AddressResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Postal address as returned by the patient API.
 *  Design ref : CWK1 Fig. 3 (Address), TRD 7.4
 *  Traces to  : FR1
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.api;

/**
 * @param line1    first address line
 * @param city     town or city
 * @param postcode postcode
 * @param country  country
 */
public record AddressResponse(String line1, String city, String postcode, String country) {
}
