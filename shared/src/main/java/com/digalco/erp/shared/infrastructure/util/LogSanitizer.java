package com.digalco.erp.shared.infrastructure.util;

/**
 * PII masking for log lines.
 * <p>
 * Every PII-bearing field that reaches SLF4J MUST pass through here first so
 * that no log line ever carries a raw NIF, email or phone number.
 * <p>
 * Masking rules (matching
 * {@code docs/specs/customer_dto_to_domain.spec} §"LogSanitizer masks PII"):
 * <ul>
 *   <li>{@link #maskVat(String)} — keep first 2 and last 2 chars, replace
 *       the middle with a fixed 4 stars. Output is always 8 chars when the
 *       input is long enough. Inputs shorter than 5 chars (or {@code null})
 *       are fully redacted as {@code "****"}.</li>
 *   <li>{@link #maskEmail(String)} — keep the first char of the local part,
 *       append {@code "***@"}, then append the domain. Inputs without an
 *       {@code '@'} or with an empty local part (or {@code null}) are fully
 *       redacted as {@code "****"}.</li>
 *   <li>{@link #maskPhone(String)} — keep first 3 and last 2 chars, replace
 *       the middle with stars so the output length equals the input length
 *       (length-preserving). Inputs shorter than 7 chars (or {@code null})
 *       are fully redacted as {@code "****"}.</li>
 * </ul>
 * The class is a final utility with a private constructor — callers reach
 * the static methods only.
 */
public final class LogSanitizer {

    private static final String REDACTED = "****";
    /** VAT middle: always exactly 4 stars (kept fixed regardless of length). */
    private static final String VAT_MIDDLE = "****";

    private LogSanitizer() {
    }

    /**
     * Masks a VAT number. Output shape: first 2 chars + {@code "****"} + last
     * 2 chars (always 8 chars when the input is long enough). Inputs shorter
     * than 5 chars (or {@code null}) are fully redacted as {@code "****"}.
     *
     * @param vat raw VAT, may be {@code null}
     * @return masked value, never {@code null}
     */
    public static String maskVat(String vat) {
        if (vat == null || vat.length() < 5) {
            return REDACTED;
        }
        return vat.substring(0, 2) + VAT_MIDDLE + vat.substring(vat.length() - 2);
    }

    /**
     * Masks an email address. Output shape: first local-part char +
     * {@code "***@"} + whole domain. Inputs without an {@code '@'}, with an
     * empty local part, or {@code null} are fully redacted as {@code "****"}.
     *
     * @param email raw email, may be {@code null}
     * @return masked value, never {@code null}
     */
    public static String maskEmail(String email) {
        if (email == null || email.isEmpty()) {
            return REDACTED;
        }
        int at = email.indexOf('@');
        if (at <= 0) {
            // Either no '@' or local part is empty → not a usable email.
            return REDACTED;
        }
        return email.charAt(0) + "***" + email.substring(at);
    }

    /**
     * Masks a phone number. Output shape: first 3 chars +
     * {@code "*".repeat(len - 5)} + last 2 chars (length-preserving when the
     * input is long enough). Inputs shorter than 7 chars (or {@code null})
     * are fully redacted as {@code "****"}.
     *
     * @param phone raw phone, may be {@code null}
     * @return masked value, never {@code null}
     */
    public static String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return REDACTED;
        }
        int middle = phone.length() - 5;
        return phone.substring(0, 3)
                + "*".repeat(middle)
                + phone.substring(phone.length() - 2);
    }
}