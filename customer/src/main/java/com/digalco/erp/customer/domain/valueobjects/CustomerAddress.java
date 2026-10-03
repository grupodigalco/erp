package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.valueobjects.Apartment;
import com.digalco.erp.shared.domain.valueobjects.City;
import com.digalco.erp.shared.domain.valueobjects.Country;
import com.digalco.erp.shared.domain.valueobjects.Floor;
import com.digalco.erp.shared.domain.valueobjects.PostalCode;
import com.digalco.erp.shared.domain.valueobjects.Province;
import com.digalco.erp.shared.domain.valueobjects.StreetName;
import com.digalco.erp.shared.domain.valueobjects.StreetNumber;
import com.digalco.erp.shared.domain.valueobjects.StreetType;

/**
 * Composite value object that holds the customer's postal address: street
 * type/name/number, floor, apartment, city, postal code, province, and
 * the country of the address (which may differ from the fiscal country in
 * {@link CustomerIdentification}).
 * <p>
 * The address itself is <strong>optional</strong>: a {@link Customer} may
 * carry a {@code null} billing address. When the address is present,
 * the mandatory sub-VOs ({@link StreetName}, {@link City},
 * {@link PostalCode}, {@link Province}) and the {@link Country country}
 * must carry non-blank content; the optional sub-VOs ({@link StreetType},
 * {@link StreetNumber}, {@link Floor}, {@link Apartment}) accept
 * {@code null} or any string verbatim.
 *
 * <p><strong>Province travels in the wire</strong> (per the user's
 * call-site requirement): Datom is the source of truth and the bridge
 * must not couple the domain to any external ERP's postal-code lookup.
 * Wingest happens to derive its {@code poblacio.PROV} column from the
 * postal code internally — that's a Wingest-side concern handled by
 * the adapter's postal lookup, NOT a domain concern. Other ERPs that
 * follow the convention "province is a separate column" (SQLpyme and
 * future adapters) can persist {@link Province#value()} verbatim.</p>
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(String, String, String, String, String, String,
 *       String, String, String, String)} — validated, for DTO → Domain.
 *       Builds all sub-VOs via their validated factories and rejects
 *       {@code null} country code / name / province.</li>
 *   <li>{@code new CustomerAddress(streetType, streetName,
 *       streetNumber, floor, apartment, city, postalCode, province,
 *       country)} — unvalidated, for Entity → Domain. The canonical
 *       constructor accepts already-built sub-VOs and wraps {@code null}
 *       on any field including the country and the province. The caller is
 *       responsible for content. See ADR-007.</li>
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
 * @param province        province / state (mandatory when address is
 *                        present; bypass canonical may pass null)
 * @param country         resolved {@link Country} (alpha-2 code + name)
 */
public record CustomerAddress(
        StreetType streetType,
        StreetName streetName,
        StreetNumber streetNumber,
        Floor floor,
        Apartment apartment,
        City city,
        PostalCode postalCode,
        Province province,
        Country country) {

    public CustomerAddress {
        // Compact constructor intentionally empty. See ADR-007.
    }

    /**
     * Validated creation from external input (DTO → Domain). Builds all
     * sub-VOs via their validated factories and validates the country
     * (alpha-2 + non-blank name) and the province (non-null, non-blank).
     *
     * @return a new {@code CustomerAddress}
     * @throws InvalidCustomerException if any required field is {@code null}
     * @throws com.digalco.erp.shared.domain.exception.InvalidCountryException
     *         if the country code is malformed or the country name is blank
     * @throws com.digalco.erp.shared.domain.exception.InvalidNameException
     *         if any mandatory sub-VO ({@code streetName}, {@code city},
     *         {@code postalCode}, {@code province}) is {@code null} or
     *         blank
     */
    public static CustomerAddress create(
            String streetType,
            String streetName,
            String streetNumber,
            String floor,
            String apartment,
            String city,
            String postalCode,
            String province,
            String addressCountryCode,
            String addressCountryName) {
        // Country.create handles both fields: code → InvalidCountryException,
        // name → InvalidNameException. We delegate the null-guard to Country
        // so the exception type matches the offending sub-field.
        Country resolved = Country.create(addressCountryCode, addressCountryName);
        // Province is mandatory when the address is present (per the user's
        // call-site requirement). The Province VO throws InvalidNameException
        // for null/blank — propagated up to the use case for 422 mapping.
        Province resolvedProvince = Province.create(province);

        return new CustomerAddress(
                StreetType.create(streetType),
                StreetName.create(streetName),
                StreetNumber.create(streetNumber),
                Floor.create(floor),
                Apartment.create(apartment),
                City.create(city),
                PostalCode.create(postalCode),
                resolvedProvince,
                resolved);
    }
}