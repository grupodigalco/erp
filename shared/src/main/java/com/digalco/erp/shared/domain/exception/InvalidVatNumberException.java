/**
 * Thrown when a {@link com.digalco.erp.shared.domain.valueobjects.VatNumber}
 * fails country-specific structural validation (unknown country, null inputs,
 * or value that does not match the country regex).
 * <p>
 * Carries both the offending {@code country} and {@code value} so logs and
 * use-case error mapping can surface the exact input that was rejected.
 */
package com.digalco.erp.shared.domain.exception;

import com.digalco.erp.shared.domain.valueobjects.CountryCode;

public final class InvalidVatNumberException extends DomainException {

    private final CountryCode country;
    private final String value;

    public InvalidVatNumberException(CountryCode country, String value) {
        super("Invalid VAT number for country " + country + ": " + value);
        this.country = country;
        this.value = value;
    }

    public CountryCode country() {
        return country;
    }

    public String value() {
        return value;
    }
}
