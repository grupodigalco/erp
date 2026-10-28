package com.digalco.erp.sales.note.domain.valueobjects;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;

import java.util.Locale;
import java.util.Optional;

public record TariffCode(String code) {

    public static final int MAX_LENGTH = 12;

    public TariffCode {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static TariffCode create(String raw) {
        if (raw == null) {
            throw new InvalidSalesNoteValueException("tariffCode", null, "must not be null");
        }
        String sanitised = sanitise(raw);
        if (sanitised.isEmpty()) {
            throw new InvalidSalesNoteValueException("tariffCode", raw, "must not be empty");
        }
        if (sanitised.length() > MAX_LENGTH) {
            throw new InvalidSalesNoteValueException("tariffCode", sanitised,
                    "must not exceed " + MAX_LENGTH + " characters");
        }
        for (int index = 0; index < sanitised.length(); index++) {
            if (!Character.isLetterOrDigit(sanitised.charAt(index))) {
                throw new InvalidSalesNoteValueException("tariffCode", sanitised,
                        "must be alphanumeric");
            }
        }
        return new TariffCode(sanitised);
    }

    // Lenient path (ADR-007): a missing or unusable tariff code is "absent", never an exception.
    public static Optional<TariffCode> find(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        String sanitised = sanitise(raw);
        if (sanitised.isEmpty() || sanitised.length() > MAX_LENGTH) {
            return Optional.empty();
        }
        for (int index = 0; index < sanitised.length(); index++) {
            if (!Character.isLetterOrDigit(sanitised.charAt(index))) {
                return Optional.empty();
            }
        }
        return Optional.of(new TariffCode(sanitised));
    }

    private static String sanitise(String raw) {
        String trimmed = raw.trim().toUpperCase(Locale.ROOT);
        return trimmed.replace(" ", "").replace(".", "").replace("-", "");
    }
}
