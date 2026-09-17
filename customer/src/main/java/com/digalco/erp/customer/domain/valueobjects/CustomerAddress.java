package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.valueobjects.CountryCode;

import java.util.Locale;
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
 * The {@link #of(String, String, String, String, String, String, String, String)}
 * factory upper-cases the {@code addressCountryCode} before delegating to
 * {@link CountryCode#valueOf(String)}, and wraps that method's
 * {@link IllegalArgumentException} (raised for unknown ISO codes) into an
 * {@link InvalidCustomerException} with {@code fieldName =
 * "addressCountryCode"}. This keeps the domain boundary free of framework
 * exception types — a non-negotiable layering rule.
 *
 * @param streetType      via sigla (e.g. {@code "CL"}, {@code "PZ"})
 * @param streetName      via name (calle, plaza, etc.)
 * @param streetNumber    door number (text to allow {@code "bis"}, etc.)
 * @param floor           floor / planta (nullable)
 * @param apartment       apartment / letra (nullable)
 * @param city            city / población
 * @param postalCode      postal code (format depends on country)
 * @param countryCode     resolved {@link CountryCode} (always upper-case)
 */
public record CustomerAddress(
        String streetType,
        String streetName,
        String streetNumber,
        String floor,
        String apartment,
        String city,
        String postalCode,
        CountryCode countryCode) {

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
     * Canonical factory. Upper-cases the supplied {@code addressCountryCode}
     * before delegating to {@link CountryCode#valueOf(String)}; an unknown
     * code (or {@code null}) raises {@link InvalidCustomerException} so the
     * domain never leaks {@link IllegalArgumentException} past its boundary.
     *
     * @param addressCountryCode ISO alpha-2 code (case-insensitive)
     * @return a new {@code CustomerAddress}
     * @throws InvalidCustomerException if any required field is {@code null}
     *         or if {@code addressCountryCode} is not a known country
     */
    public static CustomerAddress of(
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

        CountryCode resolved;
        try {
            resolved = CountryCode.valueOf(addressCountryCode.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidCustomerException("addressCountryCode");
        }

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