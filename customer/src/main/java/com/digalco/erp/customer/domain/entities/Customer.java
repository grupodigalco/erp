package com.digalco.erp.customer.domain.entities;

import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.shared.domain.exception.InvalidCustomerException;

import java.time.LocalDateTime;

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
 * {@link CustomerAddress}, {@link CustomerContact}) plus two free-form
 * scalars ({@code registrationDate}, {@code notes}). Each composite VO
 * is required; the scalars are nullable.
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
 * customer are equal regardless of which attribute snapshot they carry.
 */
public final class Customer {

    private final CustomerIdentification identification;
    private final CustomerCommercial commercial;
    private final CustomerAddress billingAddress;
    private final CustomerContact contact;
    private final LocalDateTime registrationDate;
    private final String notes;

    private Customer(CustomerIdentification identification,
                     CustomerCommercial commercial,
                     CustomerAddress billingAddress,
                     CustomerContact contact,
                     LocalDateTime registrationDate,
                     String notes) {
        this.identification = require(identification, "identification");
        this.commercial = require(commercial, "commercial");
        this.billingAddress = require(billingAddress, "billingAddress");
        this.contact = require(contact, "contact");
        // registrationDate and notes are free-form scalars; no validation.
        this.registrationDate = registrationDate;
        this.notes = notes;
    }

    private static <T> T require(T value, String fieldName) {
        if (value == null) {
            throw new InvalidCustomerException(fieldName);
        }
        return value;
    }

    /**
     * Canonical factory. Accepts the four composite VOs and the two
     * free-form scalars. Each composite VO must be non-null; scalars
     * accept {@code null}.
     *
     * @param identification   fiscal/legal identification (contains the code)
     * @param commercial       invoicing & payment attributes
     * @param billingAddress   postal address of the customer
     * @param contact          contact attributes (all fields optional)
     * @param registrationDate registration timestamp in Datom (nullable)
     * @param notes            free-form notes (nullable, any length)
     * @return a new {@code Customer}
     * @throws InvalidCustomerException if any composite VO is {@code null}
     */
    public static Customer create(CustomerIdentification identification,
                                  CustomerCommercial commercial,
                                  CustomerAddress billingAddress,
                                  CustomerContact contact,
                                  LocalDateTime registrationDate,
                                  String notes) {
        return new Customer(identification, commercial, billingAddress, contact,
                registrationDate, notes);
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

    public LocalDateTime registrationDate() {
        return registrationDate;
    }

    public String notes() {
        return notes;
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
                + ", billingType=" + commercial.billingType() + "}";
    }
}