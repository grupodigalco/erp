package com.digalco.erp.shared.domain.valueobjects.tax;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

public record VatRegime(String code) {

    private static final Pattern VAT_REGIME_PATTERN = Pattern.compile("[A-Z0-9]{2}");

    // The VO only validates the SHAPE of the code and normalises its case: the fiscal
    // taxonomy of the regime codes belongs to the master catalogue of Wingest/Datom
    // (ADR-043), so the bridge does not own the vocabulary.
    public static VatRegime of(String code) {
        if (code == null) {
            return null;
        }
        String canonical = canonicalize(code);
        if (!VAT_REGIME_PATTERN.matcher(canonical).matches()) {
            throw new InvalidVatRegimeException(code);
        }
        return new VatRegime(canonical);
    }

    // Tolerant sibling of of(): an unusable code means "absent", never an exception (read path).
    public static Optional<VatRegime> findByCode(String code) {
        if (code == null) {
            return Optional.empty();
        }
        String canonical = canonicalize(code);
        if (!VAT_REGIME_PATTERN.matcher(canonical).matches()) {
            return Optional.empty();
        }
        return Optional.of(new VatRegime(canonical));
    }

    private static String canonicalize(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }
}
