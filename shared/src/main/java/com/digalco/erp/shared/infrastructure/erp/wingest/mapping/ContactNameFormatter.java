package com.digalco.erp.shared.infrastructure.erp.wingest.mapping;

public final class ContactNameFormatter {

    private ContactNameFormatter() {
    }

    public static String format(String first, String last) {
        boolean hasFirst = first != null && !first.isBlank();
        boolean hasLast = last != null && !last.isBlank();
        if (hasFirst && hasLast) {
            return first + " " + last;
        }
        if (hasFirst) {
            return first;
        }
        if (hasLast) {
            return last;
        }
        return "";
    }
}
