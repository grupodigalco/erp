package com.digalco.erp.customer.domain.entities;

import com.digalco.erp.customer.domain.valueobjects.BillingType;
import com.digalco.erp.shared.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.valueobjects.Code;
import com.digalco.erp.shared.domain.valueobjects.LegalName;
import com.digalco.erp.shared.domain.valueobjects.TradeName;
import com.digalco.erp.shared.domain.valueobjects.VatNumber;

/**
 * Aggregate root for the {@code Customer} concept.
 * <p>
 * Datom is the external source of truth for the customer identity
 * ({@code code}). The bridge synchronises customers between Datom and the
 * external ERP; this aggregate captures the structural invariants only.
 * <p>
 * <strong>Resilience note</strong>: this class throws
 * <strong>ONLY</strong> on structural invalid input ({@code null} arguments
 * for required fields). Transient sync failures (Datom down, ERP down,
 * retries, idempotency, duplicate code against the repository) are handled
 * at the application/use-case layer, never here. This layer has no IO, no
 * Spring, no JPA, no Jakarta annotations.
 * <p>
 * Equality is intentionally based on the natural identifier {@link #code}
 * (the Datom-assigned code), not on every field. Two {@code Customer}
 * instances representing the same business customer are equal regardless of
 * which attribute snapshot they carry.
 */
public final class Customer {

    private final Code code;
    private final LegalName legalName;
    private final TradeName tradeName;
    private final VatNumber vatNumber;
    private final BillingType billingType;

    private Customer(Code code,
                     LegalName legalName,
                     TradeName tradeName,
                     VatNumber vatNumber,
                     BillingType billingType) {
        this.code = require(code, "code");
        this.legalName = require(legalName, "legalName");
        this.tradeName = require(tradeName, "tradeName");
        this.vatNumber = require(vatNumber, "vatNumber");
        this.billingType = require(billingType, "billingType");
    }

    private static <T> T require(T value, String fieldName) {
        if (value == null) {
            throw new InvalidCustomerException(fieldName);
        }
        return value;
    }

    /**
     * Factory with the {@link BillingType#DAILY} default.
     *
     * @param code      natural identifier from Datom (external source of truth)
     * @param legalName legal / registered name of the business entity
     * @param tradeName trade / commercial name of the business entity
     * @param vatNumber country-specific tax identifier (NIF/CIF/NIE/PT-NIF)
     * @return a new {@code Customer} with {@link BillingType#DAILY}
     * @throws InvalidCustomerException if any of the four arguments is {@code null}
     *                                  (each VO enforces its own invariants)
     */
    public static Customer create(Code code,
                                  LegalName legalName,
                                  TradeName tradeName,
                                  VatNumber vatNumber) {
        return create(code, legalName, tradeName, vatNumber, BillingType.DAILY);
    }

    /**
     * Full factory.
     *
     * @param code        natural identifier from Datom (external source of truth)
     * @param legalName   legal / registered name of the business entity
     * @param tradeName   trade / commercial name of the business entity
     * @param vatNumber   country-specific tax identifier (NIF/CIF/NIE/PT-NIF)
     * @param billingType invoicing cadence (non-null)
     * @return a new {@code Customer}
     * @throws InvalidCustomerException if any argument is {@code null}
     */
    public static Customer create(Code code,
                                  LegalName legalName,
                                  TradeName tradeName,
                                  VatNumber vatNumber,
                                  BillingType billingType) {
        return new Customer(code, legalName, tradeName, vatNumber, billingType);
    }

    /**
     * @return natural identifier from Datom (external source of truth).
     *         Uniqueness is enforced at the repository port, NOT here.
     */
    public Code code() {
        return code;
    }

    public LegalName legalName() {
        return legalName;
    }

    public TradeName tradeName() {
        return tradeName;
    }

    public VatNumber vatNumber() {
        return vatNumber;
    }

    public BillingType billingType() {
        return billingType;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Customer other && this.code.equals(other.code);
    }

    @Override
    public int hashCode() {
        return code.hashCode();
    }

    @Override
    public String toString() {
        return "Customer{code=" + code.value()
                + ", legalName=" + legalName.value()
                + ", tradeName=" + tradeName.value()
                + ", vatNumber=" + vatNumber.value()
                + ", billingType=" + billingType + "}";
    }
}
