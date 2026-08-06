package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidVatNumberException;

import java.util.EnumMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Country-specific tax identifier for a business entity. Constructed via the
 * {@link #of(CountryCode, String)} factory, which is the <strong>single source
 * of truth</strong> for VAT format validation. Infrastructure DTOs MUST NOT
 * duplicate the regex; they delegate here.
 * <p>
 * Supported countries and formats:
 * <ul>
 *   <li>{@link CountryCode#ES}: NIF (8 digits + letter), CIF (letter + 8 digits),
 *       NIE (letter + 7 digits + letter). Case-insensitive.</li>
 *   <li>{@link CountryCode#PT}: 9-digit NIF. First-digit entity-type validation
 *       is intentionally deferred (see design risks).</li>
 * </ul>
 * Adding a new country requires only:
 * <ol>
 *   <li>A new constant in {@link CountryCode}.</li>
 *   <li>A matching pattern entry below.</li>
 * </ol>
 *
 * @param country the issuing country
 * @param value   the VAT string (verbatim, must match the country regex)
 */
public record VatNumber(CountryCode country, String value) {

    /**
     * Per-country regex catalog. {@link EnumMap} is used (instead of
     * {@link Map#of}) so adding a country at runtime is straightforward and
     * does not require rebuilding an immutable map.
     */
    private static final Map<CountryCode, Pattern> PATTERNS = new EnumMap<>(CountryCode.class);

    static {
        // ES: NIF (8d + L) | CIF (L + 8d) | NIE (L + 7d + L). Case-insensitive.
        PATTERNS.put(
                CountryCode.ES,
                Pattern.compile("(?i)^(\\d{8}[A-Z]|[A-Z]\\d{8}|[A-Z]\\d{7}[A-Z])$"));
        // PT: 9 digits. Entity-type first-digit range validation deferred.
        PATTERNS.put(CountryCode.PT, Pattern.compile("^\\d{9}$"));
    }

    /**
     * Construct a {@code VatNumber} validating against the country's regex.
     *
     * @param country the issuing country (non-null)
     * @param value   the VAT string (non-null, must match the country pattern)
     * @return a new {@code VatNumber}
     * @throws InvalidVatNumberException if either argument is null, the
     *                                  country has no registered pattern, or
     *                                  the value does not match it
     */
    public static VatNumber of(CountryCode country, String value) {
        if (country == null || value == null) {
            throw new InvalidVatNumberException(country, value);
        }
        Pattern pattern = PATTERNS.get(country);
        if (pattern == null || !pattern.matcher(value).matches()) {
            throw new InvalidVatNumberException(country, value);
        }
        return new VatNumber(country, value);
    }
}
