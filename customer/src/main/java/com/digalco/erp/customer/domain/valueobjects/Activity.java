package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.name.InvalidNameException;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

public record Activity(Set<String> values) {

    public Activity {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static Activity of(Collection<String> activities) {
        if (activities == null) {
            throw new InvalidNameException("activity");
        }
        Set<String> checked = new LinkedHashSet<>(activities.size());
        for (String v : activities) {
            if (v == null || v.isBlank()) {
                throw new InvalidNameException("activity");
            }
            checked.add(v);
        }
        if (checked.isEmpty()) {
            throw new InvalidNameException("activity");
        }
        return new Activity(Set.copyOf(checked));
    }

    public boolean hasActivity(String activity) {
        return activity != null && values != null && values.contains(activity);
    }
}