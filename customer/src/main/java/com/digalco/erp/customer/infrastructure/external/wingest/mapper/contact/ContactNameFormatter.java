package com.digalco.erp.customer.infrastructure.external.wingest.mapper.contact;

public final class ContactNameFormatter {

    private ContactNameFormatter() {
    }

    public static String format(String first, String last) {
        if (last == null || last.isBlank()) {
            return first;
        }
        return first + " " + last;
    }
}