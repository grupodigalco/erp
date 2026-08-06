package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;

/**
 * Trade / commercial name of a business entity. Verbatim
 * from the upstream source — no {@code trim()}, no normalization. The only
 * invariant is non-null and non-blank.
 * <p>
 * Stores the value exactly as supplied. If upstream systems ever send padded
 * strings, normalization must be applied <strong>before</strong> constructing
 * this VO, never inside it.
 *
 * @param value the trade name (verbatim, non-null, non-blank)
 */
public record TradeName(String value) {

    public TradeName {
        if (value == null || value.isBlank()) {
            throw new InvalidNameException("tradeName");
        }
    }
}
