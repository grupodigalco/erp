package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidPaymentDaysException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public record PaymentDays(List<PaymentDay> days) {

    public PaymentDays {
        days = List.copyOf(days);
    }

    public static PaymentDays of(List<Integer> raw) {
        if (raw == null) {
            return null;
        }
        if (raw.isEmpty()) {
            return new PaymentDays(List.of());
        }
        Set<Integer> seen = new LinkedHashSet<>();
        for (Integer d : raw) {
            if (d == null) {
                throw new InvalidPaymentDaysException("null entry");
            }
            if (d < 1 || d > 31) {
                throw new InvalidPaymentDaysException("outOfRange:" + d);
            }
            if (!seen.add(d)) {
                throw new InvalidPaymentDaysException("duplicate:" + d);
            }
        }
        List<Integer> sorted = new ArrayList<>(seen);
        Collections.sort(sorted);
        List<PaymentDay> wrapped = new ArrayList<>(sorted.size());
        for (Integer d : sorted) {
            wrapped.add(new PaymentDay(d));
        }
        return new PaymentDays(List.copyOf(wrapped));
    }

    public List<PaymentDay> values() {
        return days;
    }
}