package com.digalco.erp.shared.infrastructure.util;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.Set;

public final class LogSanitizer {

    private static final String REDACTED = "****";

    private static final String VAT_MIDDLE = "****";

    private static final Set<String> PII_FIELDS = Set.of("vatNumber", "email", "phone");

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private LogSanitizer() {
    }

    public static String maskVat(String vat) {
        if (vat == null || vat.length() < 5) {
            return REDACTED;
        }
        return vat.substring(0, 2) + VAT_MIDDLE + vat.substring(vat.length() - 2);
    }

    public static String maskEmail(String email) {
        if (email == null || email.isEmpty()) {
            return REDACTED;
        }
        int at = email.indexOf('@');
        if (at <= 0) {
            return REDACTED;
        }
        return email.charAt(0) + "***" + email.substring(at);
    }

    public static String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return REDACTED;
        }
        int middle = phone.length() - 5;
        return phone.substring(0, 3)
                + "*".repeat(middle)
                + phone.substring(phone.length() - 2);
    }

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