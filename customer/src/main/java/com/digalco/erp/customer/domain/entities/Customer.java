package com.digalco.erp.customer.domain.entities;

import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.shared.domain.valueobjects.contact.Contact;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.customer.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.valueobjects.temporal.RegistrationDate;

import java.util.Objects;

public final class Customer {

    private final CustomerIdentification identification;
    private final CustomerCommercial commercial;
    private final PaymentMethod paymentMethod;
    private final Address billingAddress;
    private final Contact contact;
    private final RegistrationDate registrationDate;
    private final String notes;
    private final boolean active;

    public Customer(CustomerIdentification identification,
                     CustomerCommercial commercial,
                     PaymentMethod paymentMethod,
                     Address billingAddress,
                     Contact contact,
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

    public static Customer create(CustomerIdentification identification,
                                  CustomerCommercial commercial,
                                  PaymentMethod paymentMethod,
                                  Address billingAddress,
                                  Contact contact,
                                  RegistrationDate registrationDate,
                                  String notes,
                                  boolean active) {
        requireNonNull(identification, "identification");
        requireNonNull(commercial, "commercial");
        requireNonNull(paymentMethod, "paymentMethod");
        requireNonNull(registrationDate, "registrationDate");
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

    public PaymentMethod paymentMethod() {
        return paymentMethod;
    }

    public Address billingAddress() {
        return billingAddress;
    }

    public Contact contact() {
        return contact;
    }

    public RegistrationDate registrationDate() {
        return registrationDate;
    }

    public String notes() {
        return notes;
    }

    public boolean active() {
        return active;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Customer other
                && Objects.equals(identificationCode(), other.identificationCode());
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(identificationCode());
    }

    @Override
    public String toString() {
        return "Customer{code=" + (identificationCode() == null ? null : identificationCode().value())
                + ", legalName=" + (identification == null || identification.legalName() == null ? null : identification.legalName().value())
                + ", tradeName=" + (identification == null || identification.tradeName() == null ? null : identification.tradeName().value())
                + ", vatNumber=" + (identification == null || identification.vatNumber() == null ? null : identification.vatNumber().value())
                + ", billingType=" + (commercial == null ? null : commercial.billingType())
                + ", paymentMethod=" + (paymentMethod == null || paymentMethod.paymentMethod() == null ? null : paymentMethod.paymentMethod().value())
                + ", active=" + active + "}";
    }

    // The bypass constructor tolerates a null identification, so the identity accessors never
    // dereference it (ADR-007 §3.1).
    private Code identificationCode() {
        return identification == null ? null : identification.code();
    }
}