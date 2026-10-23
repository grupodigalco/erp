package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.contact;

public final class ProviderContactNameFormatter {

    private ProviderContactNameFormatter() {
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
