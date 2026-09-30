package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.valueobjects.Apartment;
import com.digalco.erp.shared.domain.valueobjects.City;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.Floor;
import com.digalco.erp.shared.domain.valueobjects.PostalCode;
import com.digalco.erp.shared.domain.valueobjects.StreetName;
import com.digalco.erp.shared.domain.valueobjects.StreetNumber;
import com.digalco.erp.shared.domain.valueobjects.StreetType;

/**
 * Composite value object that holds the customer's postal address: street
 * type/name/number, floor, apartment, city, postal code, and the country
 * of the address (which may differ from the fiscal country in
 * {@link CustomerIdentification}).
 * <p>
 * The address itself is <strong>optional</strong>: a {@link Customer} may
 * carry a {@code null} billing address. When the address is present,
 * the mandatory sub-VOs ({@link StreetName}, {@link City},
 * {@link PostalCode}) and {@code addressCountryCode} must carry
 * non-blank content; the optional sub-VOs ({@link StreetType},
 * {@link StreetNumber}, {@link Floor}, {@link Apartment}) accept
 * {@code null} or any string verbatim.
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(String, String, String, String, String, String,
 *       String, String)} — validated, for DTO → Domain. Builds all
 *       sub-VOs via their validated factories and rejects a
 *       {@code null} {@code addressCountryCode}.</li>
 *   <li>{@code new CustomerAddress(streetType, streetName,
 *       streetNumber, floor, apartment, city, postalCode,
 *       countryCode)} — unvalidated, for Entity → Domain. The
 *       canonical constructor accepts already-built sub-VOs and
 *       wraps {@code null} on any field including the country. The
 *       caller is responsible for content. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this VO.</p>
 *
 * @param streetType      via sigla (e.g. {@code "CL"}, {@code "PZ"})
 * @param streetName      via name
 * @param streetNumber    door number
 * @param floor           floor / planta
 * @param apartment       apartment / letra
 * @param city            city / población
 * @param postalCode      postal code
 * @param countryCode     resolved {@link Country}
 */
public record CustomerAddress(
        StreetType streetType,
        StreetName streetName,
        StreetNumber streetNumber,
        Floor floor,
        Apartment apartment,
        City city,
        PostalCode postalCode,
        Country countryCode) {

    public CustomerAddress {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Validated creation from external input (DTO → Domain). Parses
     * the supplied {@code addressCountryCode} through the {@link Country}
     * value object, which trims and upper-cases the input and enforces
     * the alpha-2 invariant. A {@code null} {@code addressCountryCode}
     * raises {@link InvalidCustomerException} (carrying
     * {@code "addressCountryCode"} as the offending field name) so the
     * aggregate-level rejection path remains symmetric with the other
     * customer field guards.
     *
     * @return a new {@code CustomerAddress}
     * @throws InvalidCustomerException if {@code addressCountryCode} is {@code null}
     * @throws InvalidCountryException  if {@code addressCountryCode} is malformed
     * @throws com.digalco.erp.shared.domain.exception.InvalidNameException
     *         if any mandatory sub-VO ({@code streetName}, {@code city},
     *         {@code postalCode}) is {@code null} or blank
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
        if (addressCountryCode == null) {
            throw new InvalidCustomerException("addressCountryCode");
        }

        Country resolved = Country.create(addressCountryCode);

        return new CustomerAddress(
                StreetType.create(streetType),
                StreetName.create(streetName),
                StreetNumber.create(streetNumber),
                Floor.create(floor),
                Apartment.create(apartment),
                City.create(city),
                PostalCode.create(postalCode),
                resolved);
    }
}