package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.customer.domain.exception.InvalidCurrencyException;

import java.util.Locale;

/**
 * Currency code (ISO 4217) the customer invoices in. The bridge carries
 * this attribute from Datom to the Wingest column {@code CODDIV}.
 *
 * <p>The closed set reflects the currencies the bridge currently
 * supports per the customer synchronisation spec:</p>
 *
 * <ul>
 *   <li>{@link #EUR} — Euro (Wingest code: three spaces, see
 *       {@code CustomerEntityMapper.resolveCoddiv}).</li>
 *   <li>{@link #GBP} — British pound sterling (Wingest code: {@code "003"}).</li>
 *   <li>{@link #USD} — United States dollar (Wingest code: {@code "002"}).</li>
 * </ul>
 *
 * <p>This VO is ERP-agnostic: it carries only the ISO code. The
 * ISO 4217 → Wingest {@code CODDIV} translation lives in the entity
 * mapper, not here, per ADR-002 §5 (Clean Architecture three-layer
 * split). New Wingest-side codes belong in the mapper, not in the
 * domain enum.</p>
 *
 * <p>Construction goes through {@link #fromCode(String)}, which trims
 * surrounding whitespace, upper-cases the input, and rejects anything
 * outside the declared set with {@link InvalidCurrencyException}
 * (which extends {@code DomainException} so the use case's
 * {@code catch (DomainException)} translates it to a 422).</p>
 */
public enum Currency {
    /** Euro — ISO 4217. */
    EUR,
    /** British pound sterling — ISO 4217. */
    GBP,
    /** United States dollar — ISO 4217. */
    USD;

    /**
     * Translate a wire string into the matching {@code Currency}. The
     * input is normalised (trim + upper-case) before matching. Throws
     * {@code InvalidCurrencyException} for {@code null}, blank, or any
     * code outside the declared set — the use case's existing
     * {@code catch (DomainException)} translates that exception into a
     * 422 validation failure.
     *
     * @param code wire string (case-insensitive, whitespace tolerated)
     * @return the matching enum value
     * @throws com.digalco.erp.customer.domain.exception.InvalidCurrencyException
     *         if {@code code} is {@code null}, blank, or not one of
     *         {@code "EUR"}, {@code "GBP"}, {@code "USD"}
     */
    public static Currency fromCode(String code) {
        if (code == null) {
            throw new InvalidCurrencyException(code);
        }
        String normalised = code.trim().toUpperCase(Locale.ROOT);
        if (normalised.isEmpty()) {
            throw new InvalidCurrencyException(code);
        }
        for (Currency c : values()) {
            if (c.name().equals(normalised)) {
                return c;
            }
        }
        throw new InvalidCurrencyException(code);
    }
}