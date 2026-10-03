package com.digalco.erp.customer.domain.entities;

import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.CustomerPaymentMethod;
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
 * The aggregate is composed of <strong>five</strong> composite VOs
 * ({@link CustomerIdentification}, {@link CustomerCommercial},
 * {@link CustomerPaymentMethod}, {@link CustomerAddress},
 * {@link CustomerContact}) plus three free-form scalars
 * ({@code registrationDate}, {@code notes}, {@code active}).
 * Four of the composite VOs are required
 * ({@code identification}, {@code commercial}, {@code paymentMethod},
 * {@code contact}); {@code billingAddress} is optional. Of the scalars,
 * {@code registrationDate} is <strong>required</strong> by the domain
 * invariant ("todo cliente tiene fecha de alta en Datom"), {@code notes}
 * is nullable, and {@code active} is a primitive boolean (Datom sends
 * {@code true}/{@code false} for every customer).
 *
 * <h2>Two construction paths</h2>
 *
 * <ul>
 *   <li>{@link #create(CustomerIdentification, CustomerCommercial,
 *       CustomerPaymentMethod, CustomerAddress, CustomerContact,
 *       RegistrationDate, String, boolean)} — validated, for DTO →
 *       Domain. Performs the {@code require()} checks on the four
 *       mandatory composite VOs plus the mandatory {@code registrationDate}
 *       scalar (no others).</li>
 *   <li>{@code new Customer(...)} — unvalidated, for Entity → Domain.
 *       The canonical constructor accepts any combination including
 *       {@code null} on every field. The caller is responsible for
 *       content. See ADR-007.</li>
 * </ul>
 *
 * <p>Only mappers may instantiate this aggregate.</p>
 *
 * <p>Equality is intentionally based on the natural identifier
 * ({@code identification.code()}, the Datom-assigned code), not on every
 * field. Two {@code Customer} instances representing the same business
 * customer are equal regardless of which attribute snapshot they carry
 * (including the {@code active} flag — a deactivated customer is still
 * the same business entity).</p>
 */
public final class Customer {

    private final CustomerIdentification identification;
    private final CustomerCommercial commercial;
    private final CustomerPaymentMethod paymentMethod;
    private final CustomerAddress billingAddress;
    private final CustomerContact contact;
    private final RegistrationDate registrationDate;
    private final String notes;
    private final boolean active;

    /**
     * Unvalidated canonical constructor for Entity → Domain. Accepts
     * any combination of arguments including {@code null} on every
     * field; performs no checks. Validation, when needed, lives in
     * {@link #create(CustomerIdentification, CustomerCommercial,
     * CustomerPaymentMethod, CustomerAddress, CustomerContact,
     * RegistrationDate, String, boolean)}.
     *
     * @param identification   fiscal/legal identification (contains the code)
     * @param commercial       invoicing & non-payment attributes
     * @param paymentMethod    payment-method name + optional payment days
     * @param billingAddress   postal address of the customer (nullable)
     * @param contact          contact attributes (nullable)
     * @param registrationDate registration timestamp in Datom (nullable on
     *                            the bypass path; required on
     *                            {@link #create})
     * @param notes            free-form notes (nullable, any length)
     * @param active           whether the customer is currently active in Datom
     */
    public Customer(CustomerIdentification identification,
                     CustomerCommercial commercial,
                     CustomerPaymentMethod paymentMethod,
                     CustomerAddress billingAddress,
                     CustomerContact contact,
                     RegistrationDate registrationDate,
                     String notes,
                     boolean active) {
        this.identification = identification;
        this.commercial = commercial;
        this.paymentMethod = paymentMethod;
        this.billingAddress = billingAddress;
        this.contact = contact;
        this.registrationDate = registrationDate;
        this.notes = notes;
        this.active = active;
    }

    /**
     * Validated creation from external input (DTO → Domain). Performs
     * the {@code require()} checks on the three mandatory composite VOs
     * ({@code identification}, {@code commercial}, {@code paymentMethod})
     * plus the mandatory {@code registrationDate} scalar (the
     * "todo cliente tiene fecha de alta en Datom" business invariant).
     * {@code billingAddress} and {@code contact} are optional by design;
     * {@code notes} is the only nullable scalar left.
     *
     * @param identification   fiscal/legal identification (contains the code)
     * @param commercial       invoicing & non-payment attributes
     * @param paymentMethod    payment-method name + optional payment days
     * @param billingAddress   postal address of the customer (nullable)
     * @param contact          contact attributes (nullable)
     * @param registrationDate registration timestamp in Datom (required;
     *                            validated by {@link RegistrationDate})
     * @param notes            free-form notes (nullable, any length)
     * @param active           whether the customer is currently active in Datom
     * @return a new {@code Customer}
     * @throws InvalidCustomerException if {@code identification},
     *         {@code commercial}, {@code paymentMethod} or
     *         {@code registrationDate} is {@code null}
     */
    public static Customer create(CustomerIdentification identification,
                                  CustomerCommercial commercial,
                                  CustomerPaymentMethod paymentMethod,
                                  CustomerAddress billingAddress,
                                  CustomerContact contact,
                                  RegistrationDate registrationDate,
                                  String notes,
                                  boolean active) {
        requireNonNull(identification, "identification");
        requireNonNull(commercial, "commercial");
        requireNonNull(paymentMethod, "paymentMethod");
        requireNonNull(registrationDate, "registrationDate");
        // billingAddress and contact are optional; notes is the only nullable scalar.
        return new Customer(identification, commercial, paymentMethod,
                billingAddress, contact, registrationDate, notes, active);
    }

    private static <T> T requireNonNull(T value, String fieldName) {
        if (value == null) {
            throw new InvalidCustomerException(fieldName);
        }
        return value;
    }

    public CustomerIdentification identification() {
        return identification;
    }

    public CustomerCommercial commercial() {
        return commercial;
    }

    public CustomerPaymentMethod paymentMethod() {
        return paymentMethod;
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
                + ", paymentMethod=" + paymentMethod.paymentMethod().value()
                + ", active=" + active + "}";
    }
}