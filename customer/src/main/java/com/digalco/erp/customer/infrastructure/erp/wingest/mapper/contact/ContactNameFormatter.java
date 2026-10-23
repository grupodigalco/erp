package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.contact;

public final class ContactNameFormatter {

    private ContactNameFormatter() {
    }

    public static String format(String first, String last) {
        if (first == null) {
            return "";
        }
        if (last == null || last.isBlank()) {
            return first;
        }
        return first + " " + last;
    }
}