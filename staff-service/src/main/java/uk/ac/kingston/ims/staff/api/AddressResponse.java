/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : staff-service
 *  File       : AddressResponse.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Postal address as returned by the staff API.
 *  Design ref : CWK1 Fig. 3 (Address), TRD 7.5
 *  Traces to  : FR3
 * ============================================================================
 */
package uk.ac.kingston.ims.staff.api;

/**
 * @param line1    first address line
 * @param city     town or city
 * @param postcode postcode
 * @param country  country
 */
public record AddressResponse(String line1, String city, String postcode, String country) {
}
