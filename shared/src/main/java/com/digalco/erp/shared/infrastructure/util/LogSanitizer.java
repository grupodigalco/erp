package com.digalco.erp.shared.infrastructure.util;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.Set;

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
 *   <li>{@link #sanitize(Object)} — generic overload that JSON-serialises any
 *       DTO and walks the tree masking every field whose name matches the
 *       PII registry ({@code vatNumber}, {@code email}, {@code phone}).</li>
 * </ul>
 * The class is a final utility with a private constructor — callers reach
 * the static methods only.
 */
public final class LogSanitizer {

    private static final String REDACTED = "****";
    /** VAT middle: always exactly 4 stars (kept fixed regardless of length). */
    private static final String VAT_MIDDLE = "****";
    /** Field names treated as PII by {@link #sanitize(Object)}. */
    private static final Set<String> PII_FIELDS = Set.of("vatNumber", "email", "phone");

    private static final ObjectMapper MAPPER = new ObjectMapper();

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

    /**
     * Generic masker for any DTO. JSON-serialises the input, walks the
     * resulting tree and replaces every text value of a PII-registered
     * field with the appropriate mask. Object graph is mutated in-place
     * for {@link ObjectNode}s.
     * <p>
     * Returns the serialised JSON string, suitable for {@code log.info(...)}.
     * Inputs that fail to serialise fall back to {@link Object#toString()}
     * — logging should never throw.
     *
     * @param dto any object, may be {@code null}
     * @return sanitised representation, never {@code null}
     */
    public static String sanitize(Object dto) {
        if (dto == null) {
            return "null";
        }
        try {
            JsonNode root = MAPPER.valueToTree(dto);
            maskTree(root);
            return root.toString();
        } catch (RuntimeException ex) {
            // Logging must never throw. Fall back to a safe representation.
            return "<sanitize-failed:" + dto.getClass().getSimpleName() + ">";
        }
    }

    private static void maskTree(JsonNode node) {
        if (node instanceof ObjectNode obj) {
            var fields = obj.properties().iterator();
            while (fields.hasNext()) {
                var entry = fields.next();
                String name = entry.getKey();
                JsonNode child = entry.getValue();
                if (PII_FIELDS.contains(name) && child.isString()) {
                    obj.put(name, maskFor(name, child.asString()));
                } else {
                    maskTree(child);
                }
            }
        } else if (node.isArray()) {
            for (JsonNode child : node) {
                maskTree(child);
            }
        }
    }

    private static String maskFor(String fieldName, String raw) {
        return switch (fieldName) {
            case "vatNumber" -> maskVat(raw);
            case "email" -> maskEmail(raw);
            case "phone" -> maskPhone(raw);
            default -> REDACTED; // unreachable; defensive
        };
    }
}