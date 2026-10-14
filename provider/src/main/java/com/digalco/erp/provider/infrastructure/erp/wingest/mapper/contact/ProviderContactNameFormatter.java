package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.contact;

public final class ProviderContactNameFormatter {

    private ProviderContactNameFormatter() {
    }

    public static String format(String first, String last) {
        if (last == null || last.isBlank()) {
            return first == null ? "" : first;
        }
        return first + " " + last;
    }
}
