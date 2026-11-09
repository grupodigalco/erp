package com.digalco.erp.provider.domain.entities;

import com.digalco.erp.provider.domain.exception.InvalidProviderException;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.provider.domain.valueobjects.ProviderCommercial;
import com.digalco.erp.shared.domain.valueobjects.contact.Contact;
import com.digalco.erp.provider.domain.valueobjects.ProviderIdentification;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.temporal.RegistrationDate;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;

import java.util.Objects;

public final class Provider {

    private final ProviderIdentification identification;
    private final ProviderCommercial commercial;
    private final PaymentMethod paymentMethod;
    private final Address billingAddress;
    private final Contact contact;
    private final RegistrationDate registrationDate;
    private final String notes;
    private final boolean active;

    public Provider(ProviderIdentification identification,
                     ProviderCommercial commercial,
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

    public static Provider create(ProviderIdentification identification,
                                  ProviderCommercial commercial,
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
        return new Provider(identification, commercial, paymentMethod,
                billingAddress, contact, registrationDate, notes, active);
    }

    private static <T> T requireNonNull(T value, String fieldName) {
        if (value == null) {
            throw new InvalidProviderException(fieldName);
        }
        return value;
    }

    public ProviderIdentification identification() {
        return identification;
    }

    public ProviderCommercial commercial() {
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
        return o instanceof Provider other
                && Objects.equals(identificationCode(), other.identificationCode());
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(identificationCode());
    }

    @Override
    public String toString() {
        return "Provider{code=" + (identificationCode() == null ? null : identificationCode().value())
                + ", legalName=" + (identification == null || identification.legalName() == null ? null : identification.legalName().value())
                + ", tradeName=" + (identification == null || identification.tradeName() == null ? null : identification.tradeName().value())
                + ", vatNumber=" + (identification == null || identification.vatNumber() == null ? null : identification.vatNumber().value())
                + ", providerType=" + (commercial == null ? null : commercial.providerType())
                + ", isoStatus=" + (commercial == null ? null : commercial.isoStatus())
                + ", paymentMethod=" + (paymentMethod == null || paymentMethod.paymentMethod() == null ? null : paymentMethod.paymentMethod().value())
                + ", active=" + active + "}";
    }

    // The bypass constructor tolerates a null identification, so the identity accessors never
    // dereference it (ADR-007 §3.1).
    private Code identificationCode() {
        return identification == null ? null : identification.code();
    }
}