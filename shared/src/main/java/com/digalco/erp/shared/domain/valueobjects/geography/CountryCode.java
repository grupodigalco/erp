package com.digalco.erp.shared.domain.valueobjects.geography;


import java.util.regex.Pattern;

public record CountryCode(String value) {

    public static final int LENGTH = 2;
    private static final Pattern PATTERN = Pattern.compile("[A-Z]{" + LENGTH + "}");

    public static final CountryCode SPAIN = create("ES");
    public static final CountryCode PORTUGAL = create("PT");

    public CountryCode {
    }

    public static CountryCode create(String code) {
        if (code == null) {
            throw new InvalidCountryException(null, "must not be null");
        }
        String normalized = code.trim().toUpperCase();
        if (!PATTERN.matcher(normalized).matches()) {
            throw new InvalidCountryException(normalized,
                    "must be exactly " + LENGTH + " letters matching [A-Z]{" + LENGTH + "}");
        }
        return new CountryCode(normalized);
    }
}