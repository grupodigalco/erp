package com.digalco.erp.shared.infrastructure.erp.wingest.mapping;

public final class AddressFormatter {

    private AddressFormatter() {
    }

    // maxLength is the capacity of the street column that the caller writes
    // (cal1 for customers, call1 for providers) — the cap belongs to the
    // owning module, never to this shared formatter.
    public static String formatStreet(String type,
                                      String name,
                                      String number,
                                      String floor,
                                      String apartment,
                                      int maxLength) {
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
        if (result.length() > maxLength) {
            return result.substring(0, maxLength);
        }
        return result;
    }

    private static boolean isPresent(String s) {
        return s != null && !s.isBlank();
    }
}
