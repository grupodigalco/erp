package com.digalco.erp.customer.domain.entities;

import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.RegistrationDate;
import com.digalco.erp.shared.domain.exception.InvalidCustomerException;

/**
 * Aggregate root for the {@code Customer} concept.
 * <p>
 * Datom is the external source of truth for the customer identity
 * (the {@code code} inside {@link CustomerIdentification}). The bridge
 * synchronises customers between Datom and the external ERP; this
 * aggregate captures the structural invariants only.
 * <p>
 * The aggregate is composed of four composite VOs
 * ({@link CustomerIdentification}, {@link CustomerCommercial},
 * {@link CustomerAddress}, {@link CustomerContact}) plus three free-form
 * scalars ({@code registrationDate}, {@code notes}, {@code active}).
 * Each composite VO is required; the scalars are nullable except for
 * {@code active}, which is a primitive boolean and therefore always has
 * a value (Datom sends {@code true}/{@code false} for every customer).
 * <p>
 * <strong>Resilience note</strong>: this class throws
 * <strong>ONLY</strong> on structural invalid input ({@code null}
 * arguments for the required composite VOs). Transient sync failures
 * (Datom down, ERP down, retries, idempotency, duplicate code against
 * the repository) are handled at the application/use-case layer, never
 * here. This layer has no IO, no Spring, no JPA, no Jakarta annotations.
 * <p>
 * Equality is intentionally based on the natural identifier
 * ({@code identification.code()}, the Datom-assigned code), not on every
 * field. Two {@code Customer} instances representing the same business
 * customer are equal regardless of which attribute snapshot they carry
 * (including the {@code active} flag — a deactivated customer is still
 * the same business entity).
 */
public final class Customer {

    private final CustomerIdentification identification;
    private final CustomerCommercial commercial;
    private final CustomerAddress billingAddress;
    private final CustomerContact contact;
    private final RegistrationDate registrationDate;
    private final String notes;
    private final boolean active;

    private Customer(CustomerIdentification identification,
                     CustomerCommercial commercial,
                     CustomerAddress billingAddress,
                     CustomerContact contact,
                     RegistrationDate registrationDate,
                     String notes,
                     boolean active) {
        this.identification = require(identification, "identification");
        this.commercial = require(commercial, "commercial");
        this.billingAddress = require(billingAddress, "billingAddress");
        this.contact = require(contact, "contact");
        // registrationDate is a VO with its own invariant (not in future);
        // notes is a free-form scalar; no validation here.
        this.registrationDate = registrationDate;
        this.notes = notes;
        // active is a primitive boolean — no nullability, no validation.
        this.active = active;
    }

    private static <T> T require(T value, String fieldName) {
        if (value == null) {
            throw new InvalidCustomerException(fieldName);
        }
        return value;
    }

    /**
     * Canonical factory. Accepts the four composite VOs and the three
     * scalars. Each composite VO must be non-null; {@code registrationDate}
     * and {@code notes} accept {@code null}; {@code active} is a primitive
     * boolean (Datom sends {@code true}/{@code false} for every customer).
     *
     * @param identification   fiscal/legal identification (contains the code)
     * @param commercial       invoicing & payment attributes
     * @param billingAddress   postal address of the customer
     * @param contact          contact attributes (all fields optional)
     * @param registrationDate registration timestamp in Datom (nullable,
     *                            validated by {@link RegistrationDate} —
     *                            rejects future timestamps)
     * @param notes            free-form notes (nullable, any length)
     * @param active           whether the customer is currently active in Datom
     * @return a new {@code Customer}
     * @throws InvalidCustomerException if any composite VO is {@code null}
     */
    public static Customer create(CustomerIdentification identification,
                                  CustomerCommercial commercial,
                                  CustomerAddress billingAddress,
                                  CustomerContact contact,
                                  RegistrationDate registrationDate,
                                  String notes,
                                  boolean active) {
        return new Customer(identification, commercial, billingAddress, contact,
                registrationDate, notes, active);
    }

    public CustomerIdentification identification() {
        return identification;
    }

    public CustomerCommercial commercial() {
        return commercial;
    }

    public CustomerAddress billingAddress() {
        return billingAddress;
    }

    public CustomerContact contact() {
        return contact;
    }

    public RegistrationDate registrationDate() {
        return registrationDate;
    }

    public String notes() {
        return notes;
    }

    /**
     * Whether the customer is currently active in Datom. Inactive customers
     * are still valid {@code Customer} entities (the natural identifier
     * identifies them uniquely); the flag only describes lifecycle state.
     *
     * @return {@code true} if the customer is active, {@code false} otherwise
     */
    public boolean active() {
        return active;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Customer other
                && this.identification.code().equals(other.identification.code());
    }

    @Override
    public int hashCode() {
        return identification.code().hashCode();
    }

    @Override
    public String toString() {
        return "Customer{code=" + identification.code().value()
                + ", legalName=" + identification.legalName().value()
                + ", tradeName=" + identification.tradeName().value()
                + ", vatNumber=" + identification.vatNumber().value()
                + ", billingType=" + commercial.billingType()
                + ", active=" + active + "}";
    }
}