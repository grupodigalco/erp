package com.digalco.erp.provider.infrastructure.erp.wingest.mapper;

public final class ProviderAddressFormatter {

    // Cap mirrors @Column(length=100) on ProviderEntityAddress.call1
    private static final int CAL1_MAX = 100;

    private ProviderAddressFormatter() {
    }

    public static String formatStreet(String type, String name, String number, String floor, String apartment) {
        StringBuilder sb = new StringBuilder();
        if (isPresent(type)) {
            sb.append(type);
        }
        if (isPresent(name)) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(name);
        }
        if (isPresent(number)) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(number);
        }
        if (isPresent(floor)) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(floor);
            if (isPresent(apartment)) {
                sb.append(' ').append(apartment);
            }
        } else if (isPresent(apartment)) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(apartment);
        }
        String result = sb.toString();
        if (result.length() > CAL1_MAX) {
            return result.substring(0, CAL1_MAX);
        }
        return result;
    }

    private static boolean isPresent(String s) {
        return s != null && !s.isBlank();
    }
}
