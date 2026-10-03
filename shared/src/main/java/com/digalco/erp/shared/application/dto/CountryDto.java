package com.digalco.erp.shared.application.dto;

import com.digalco.erp.shared.domain.valueobjects.Country;

/**
 * Wire DTO for {@link Country} on the customer API. Mirrors the domain VO
 * shape (alpha-2 code + human-readable name) so Datom can round-trip the
 * country's name through the bridge without a separate lookup.
 *
 * <p>Co-located in {@code shared/} because the {@code Country} VO is
 * consumed by ≥2 business modules per ADR-005 §6 (customer/ now; provider/,
 * sales/, purchasing/ in future changes).</p>
 *
 * <p>This DTO carries no SpringDoc annotations because the {@code shared/}
 * module does not depend on {@code springdoc-openapi} (per AGENTS.md §4.2,
 * Swagger lives in the HTTP-transport modules). Consumers wrap this DTO in
 * their own wire contract without losing field semantics — see the
 * customer module's DTOs for the annotated contract.</p>
 */
public record CountryDto(

        String countryCode,

        String name
) {

    /**
     * Builds a DTO from a domain {@link Country}. Inverse of the
     * validation performed by {@code CustomerMapper.toDomain}: unwraps
     * the inner {@code CountryCode} to its primitive String and emits
     * the {@code name} verbatim. {@code Country.name} is non-blank per
     * the validated factory, so the DTO's {@code name} is also non-blank.
     *
     * @param country the domain country (nullable — yields {@code null} DTO when the aggregate's
     *                country field is null)
     * @return a new {@code CountryDto}, or {@code null} when {@code country} is {@code null}
     */
    public static CountryDto from(Country country) {
        if (country == null) {
            return null;
        }
        return new CountryDto(country.code().value(), country.name());
    }
}