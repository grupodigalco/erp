package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;

/**
 * Legal / registered name of a business entity. Verbatim from
 * the upstream source — no {@code trim()}, no normalization. The only
 * invariant is non-null and non-blank; defensive length limits are deferred
 * to the infrastructure layer once column widths are known.
 * <p>
 * Stores the value exactly as supplied. If upstream systems ever send padded
 * strings, normalization must be applied <strong>before</strong> constructing
 * this VO, never inside it.
 *
 * @param value the legal name (verbatim, non-null, non-blank)
 */
public record LegalName(String value) {

    public LegalName {
        if (value == null || value.isBlank()) {
            throw new InvalidNameException("legalName");
        }
    }

    /**
     * Factory mirroring the canonical record constructor. Reserved as a seam
     * to add normalization or registration logic later without breaking
     * existing call sites.
     *
     * @param value the legal name (verbatim, non-null, non-blank)
     * @return a new {@code LegalName}
     * @throws InvalidNameException if {@code value} is {@code null} or blank
     */
    public static LegalName create(String value) {
        return new LegalName(value);
    }
}
