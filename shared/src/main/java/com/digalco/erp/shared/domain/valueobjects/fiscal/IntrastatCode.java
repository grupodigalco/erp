package com.digalco.erp.shared.domain.valueobjects.fiscal;

import java.util.Locale;
import java.util.Optional;

public record IntrastatCode(String value) {

    public static final String NO_CUSTOMS = "1";

    public static final String NOT_APPLICABLE = "2";

    public static final int MAX_LENGTH = 12;

    private static final String REASON =
            "must be '1', '2', eight digits or an ASCII alphanumeric heading of at most "
                    + MAX_LENGTH + " characters with a digit";

    public IntrastatCode {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static IntrastatCode create(String raw) {
        String normalised = normalise(raw);
        if (isAccepted(normalised)) {
            return new IntrastatCode(normalised);
        }
        throw new InvalidIntrastatCodeException(raw, REASON);
    }

    // Lenient path (ADR-007): the read path hydrates rows written before the heading existed,
    // so an unusable code is "absent", never an exception.
    public static Optional<IntrastatCode> find(String raw) {
        String normalised = normalise(raw);
        if (!isAccepted(normalised)) {
            return Optional.empty();
        }
        return Optional.of(new IntrastatCode(normalised));
    }

    private static String normalise(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim().toUpperCase(Locale.ROOT);
        return trimmed.replace(" ", "").replace(".", "").replace("-", "");
    }

    private static boolean isAccepted(String candidate) {
        if (candidate == null || candidate.isEmpty() || candidate.length() > MAX_LENGTH) {
            return false;
        }
        boolean hasDigit = false;
        for (int index = 0; index < candidate.length(); index++) {
            char character = candidate.charAt(index);
            boolean letter = character >= 'A' && character <= 'Z';
            boolean digit = character >= '0' && character <= '9';
            if (!letter && !digit) {
                return false;
            }
            if (digit) {
                hasDigit = true;
            }
        }
        return hasDigit;
    }
}
