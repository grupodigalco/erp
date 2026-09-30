package com.digalco.erp.shared.infrastructure.external.projection;

/**
 * Read-only projection of one {@code poblacio} row: postal code, population
 * (city), province, country name, and ISO 3166-1 alpha-3 country code.
 * Returned by {@code ErpPostalCodeGateway} adapters when the
 * cascading-fallback lookup resolves to a row.
 * <p>
 * Lives in {@code infrastructure/external/projection/}, NOT
 * {@code domain/valueobjects/} &mdash; it is a database projection, not a
 * domain value object. Reference data (postal codes, payment methods, etc.)
 * does not belong in {@code domain/} because its origin and invariants come
 * from the external ERP, not from the bridge's own business rules.
 * <p>
 * Per AGENTS.md §2.1 (exception clause) and ADR-005
 * (reference-data projections), ports that read external reference data
 * may return projection types like this one. The use case
 * {@code LocatePostalCodeUseCase} orchestrates the business-level fallback
 * logic on top of the projection.
 *
 * @param codpos      postal code (non-null, trimmed, length &isin; [1, 10])
 * @param city        city / town name (non-null)
 * @param province    province name (non-null)
 * @param country     country name from the {@code PAIS} column (non-null)
 * @param countryCode ISO 3166-1 alpha-2 country code from the {@code CODPAIS} column (non-null)
 */
public record PostalCodeProjection(
        String codpos,
        String city,
        String province,
        String country,
        String countryCode) {
}
