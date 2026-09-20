package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;

/**
 * Activity classification assigned to a customer in Datom
 * (e.g. "Particular", "Empresa", "Organismo Público"). Verbatim from
 * the upstream source — no {@code trim()}, no normalisation.
 * <p>
 * The list of values is <em>open</em> and may change in Datom without
 * notice, so the VO validates <strong>shape only</strong> (non-null,
 * non-blank), not content. Length limits are deferred to the
 * infrastructure layer once column widths are known (the wingest
 * {@code ACTIVIDAD} column is {@code varchar(75)}).
 *
 * @param value the activity verbatim (non-null, non-blank)
 */
public record Activity(String value) {

    public Activity {
        if (value == null || value.isBlank()) {
            throw new InvalidNameException("activity");
        }
    }
}