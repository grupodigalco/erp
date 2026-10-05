package com.digalco.erp.customer.domain.entities;

import com.digalco.erp.customer.domain.valueobjects.CustomerAddress;
import com.digalco.erp.customer.domain.valueobjects.CustomerCommercial;
import com.digalco.erp.customer.domain.valueobjects.CustomerContact;
import com.digalco.erp.customer.domain.valueobjects.CustomerIdentification;
import com.digalco.erp.customer.domain.valueobjects.CustomerPaymentMethod;
import com.digalco.erp.customer.domain.exception.InvalidCustomerException;
import com.digalco.erp.shared.domain.valueobjects.temporal.RegistrationDate;

public final class Customer {

    private final CustomerIdentification identification;
    private final CustomerCommercial commercial;
    private final CustomerPaymentMethod paymentMethod;
    private final CustomerAddress billingAddress;
    private final CustomerContact contact;
    private final RegistrationDate registrationDate;
    private final String notes;
    private final boolean active;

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