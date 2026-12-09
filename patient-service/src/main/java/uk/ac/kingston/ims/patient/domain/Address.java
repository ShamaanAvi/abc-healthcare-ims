/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : Address.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Postal address value object, embedded in Person
 *               (composition: an address has no identity of its own).
 *  Design ref : CWK1 Fig. 3 (Address), TRD 7.4
 *  Traces to  : FR1, C-1
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.util.Objects;

/** Immutable once created; replace the whole address to change it. */
@Embeddable
public class Address {

    @Column(name = "address_line1", length = 120)
    private String line1;

    @Column(name = "address_city", length = 60)
    private String city;

    @Column(name = "address_postcode", length = 10)
    private String postcode;

    @Column(name = "address_country", length = 60)
    private String country;

    /** Required by JPA. */
    protected Address() {
    }

    /**
     * @param line1    first address line
     * @param city     town or city
     * @param postcode postal code
     * @param country  country
     */
    public Address(String line1, String city, String postcode, String country) {
        this.line1 = line1;
        this.city = city;
        this.postcode = postcode;
        this.country = country;
    }

    /** @return first address line */
    public String getLine1() {
        return line1;
    }

    /** @return town or city */
    public String getCity() {
        return city;
    }

    /** @return postal code */
    public String getPostcode() {
        return postcode;
    }

    /** @return country */
    public String getCountry() {
        return country;
    }

    /** Value equality: two addresses are equal if every field is equal. */
    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Address address)) {
            return false;
        }
        return Objects.equals(line1, address.line1) && Objects.equals(city, address.city)
                && Objects.equals(postcode, address.postcode) && Objects.equals(country, address.country);
    }

    @Override
    public int hashCode() {
        return Objects.hash(line1, city, postcode, country);
    }
}
