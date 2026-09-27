package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.valueobjects.Country;

import java.util.Objects;

/**
 * Composite value object that holds the customer's postal address: street
 * type/name/number, floor, apartment, city, postal code, and the country
 * of the address (which may differ from the fiscal country in
 * {@link CustomerIdentification}).
 * <p>
 * Every field is required; any {@code null} argument (after the country
 * code is parsed) triggers {@link InvalidCustomerException} with the
 * offending field name.
 * <p>
 * The {@link #create(String, String, String, String, String, String, String, String)}
 * factory parses the {@code addressCountryCode} through the {@link Country}
 * value object (alpha-2 invariant). A malformed country (e.g. {@code "ITA"},
 * {@code "X"}, {@code null}) raises {@code InvalidCountryException}, which
 * is a {@code DomainException} that the use-case boundary already translates
 * to {@code ErrorSincronizacion.ValidationError} → 422 (ADR-006 §1.1).
 *
 * @param streetType      via sigla (e.g. {@code "CL"}, {@code "PZ"})
 * @param streetName      via name (calle, plaza, etc.)
 * @param streetNumber    door number (text to allow {@code "bis"}, etc.)
 * @param floor           floor / planta (nullable)
 * @param apartment       apartment / letra (nullable)
 * @param city            city / población
 * @param postalCode      postal code (format depends on country)
 * @param countryCode     resolved {@link Country} (always upper-case alpha-2)
 */
public record CustomerAddress(
        String streetType,
        String streetName,
        String streetNumber,
        String floor,
        String apartment,
        String city,
        String postalCode,
        Country countryCode) {

    public CustomerAddress {
        Objects.requireNonNull(streetType, "streetType");
        Objects.requireNonNull(streetName, "streetName");
        Objects.requireNonNull(streetNumber, "streetNumber");
        Objects.requireNonNull(city, "city");
        Objects.requireNonNull(postalCode, "postalCode");
        Objects.requireNonNull(countryCode, "countryCode");
        // floor and apartment are optional (nullable by design).
    }

    /**
     * Canonical factory. Parses the supplied {@code addressCountryCode} through
     * the {@link Country} value object, which trims and upper-cases the input
     * and enforces the alpha-2 invariant. A malformed or {@code null} country
     * raises {@code InvalidCountryException extends DomainException}, which
     * the use-case boundary translates to a 422 {@code ValidationError}.
     *
     * @param addressCountryCode ISO alpha-2 code (case-insensitive)
     * @return a new {@code CustomerAddress}
     * @throws InvalidCustomerException if any required field is {@code null}
     */
    public static CustomerAddress create(
            String streetType,
            String streetName,
            String streetNumber,
            String floor,
            String apartment,
            String city,
            String postalCode,
            String addressCountryCode) {
        require(streetType, "streetType");
        require(streetName, "streetName");
        require(streetNumber, "streetNumber");
        require(city, "city");
        require(postalCode, "postalCode");
        require(addressCountryCode, "addressCountryCode");
        // floor / apartment are nullable by design (don't validate them).

        Country resolved = new Country(addressCountryCode);

        return new CustomerAddress(
                streetType, streetName, streetNumber, floor, apartment,
                city, postalCode, resolved);
    }

    private static <T> T require(T value, String fieldName) {
        if (value == null) {
            throw new InvalidCustomerException(fieldName);
        }
        return value;
    }
}