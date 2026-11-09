package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.name.InvalidNameException;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

public record Activity(Set<String> values) {

    public Activity {
        // Compact constructor intentionally empty. See ADR-007.
    }

    public static Activity create(Collection<String> activities) {
        if (activities == null) {
            throw new InvalidNameException("activity");
        }
        Set<String> checked = new LinkedHashSet<>();
        for (String v : activities) {
            if (v == null) {
                throw new InvalidNameException("activity");
            }
            String trimmed = v.trim();
            if (trimmed.isBlank()) {
                throw new InvalidNameException("activity");
            }
            checked.add(trimmed);
        }
        if (checked.isEmpty()) {
            throw new InvalidNameException("activity");
        }
        return new Activity(Collections.unmodifiableSet(checked));
    }

    public boolean hasActivity(String activity) {
        return activity != null && values != null && values.contains(activity);
    }
}
