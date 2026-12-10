/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : cli-client
 *  File       : Address.java
 *  Author     : Shaamil
 *  Created    : 2026-12-10
 *  Purpose    : Postal address as sent to and returned by patient-service.
 *  Design ref : TRD 13 (CLI uses the same REST API as the web client)
 *  Traces to  : FR1
 * ============================================================================
 */
package uk.ac.kingston.ims.cli.model;

/**
 * Address value used in patient requests and responses.
 *
 * @param line1    first address line
 * @param city     town or city
 * @param postcode postcode
 * @param country  country
 */
public record Address(String line1, String city, String postcode, String country) {
}
