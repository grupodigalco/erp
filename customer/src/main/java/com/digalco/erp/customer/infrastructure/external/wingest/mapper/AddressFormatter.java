package com.digalco.erp.customer.infrastructure.external.wingest.mapper;

public final class AddressFormatter {

    private AddressFormatter() {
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
        if (result.length() > 100) {
            return result.substring(0, 100);
        }
        return result;
    }

    private static boolean isPresent(String s) {
        return s != null && !s.isBlank();
    }
}