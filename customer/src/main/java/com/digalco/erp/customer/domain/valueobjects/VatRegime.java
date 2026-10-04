package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidVatRegimeException;

import java.util.regex.Pattern;

public record VatRegime(String code) {

    private static final Pattern VAT_REGIME_PATTERN = Pattern.compile("[A-Z0-9]{2}");

    public static VatRegime of(String code) {
        if (code == null) {
            return null;
        }
        if (!VAT_REGIME_PATTERN.matcher(code).matches()) {
            throw new InvalidVatRegimeException(code);
        }
        return new VatRegime(code);
    }
}