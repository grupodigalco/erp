package com.digalco.erp.customer.domain.valueobjects;

/**
 * Invoicing cadence for the customer. Defines how the external ERP issues
 * invoices from the tickets emitted by Datom.
 *
 * <ul>
 *   <li>{@link #DAILY} — daily invoicing at end of business day.</li>
 *   <li>{@link #WEEKLY} — cumulative invoicing every Friday.</li>
 *   <li>{@link #MONTHLY} — invoicing at end of the monthly cycle.</li>
 *   <li>{@link #DEPOSIT30} — invoice issued with 30-day deposit; allows
 *       returns and credit notes.</li>
 * </ul>
 *
 * The default value for new customers is {@link #DAILY} — see
 * {@link com.digalco.erp.customer.domain.entities.Customer#create}.
 */
public enum BillingType {
    /** Daily invoicing (default value). */
    DAILY,
    /** Weekly invoicing, normally on Fridays. */
    WEEKLY,
    /** Invoicing at the close of the monthly cycle. */
    MONTHLY,
    /** Invoice with 30-day deposit; allows returns and credit notes. */
    DEPOSIT30
}
