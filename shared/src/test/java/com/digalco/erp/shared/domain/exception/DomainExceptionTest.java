package com.digalco.erp.shared.domain.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("DomainException hierarchy")
class DomainExceptionTest {

    @Test
    @DisplayName("InvalidCodeException is a DomainException")
    void invalidCode_isDomainException() {
        var ex = new InvalidCodeException(0);
        assertThat(ex).isInstanceOf(DomainException.class);
    }

    @Test
    @DisplayName("InvalidNameException is a DomainException")
    void invalidName_isDomainException() {
        var ex = new InvalidNameException("legalName");
        assertThat(ex).isInstanceOf(DomainException.class);
    }

    @Test
    @DisplayName("InvalidVatNumberException is a DomainException (null-args marker)")
    void invalidVatNumber_isDomainException() {
        var ex = new InvalidVatNumberException();
        assertThat(ex).isInstanceOf(DomainException.class);
    }

    @Test
    @DisplayName("InvalidCustomerException is a DomainException")
    void invalidCustomer_isDomainException() {
        var ex = new InvalidCustomerException("code");
        assertThat(ex).isInstanceOf(DomainException.class);
    }

    @Test
    @DisplayName("InvalidCodeException carries the offending value and message")
    void invalidCode_payloadAndMessage() {
        var ex = new InvalidCodeException(-5);
        assertThat(ex.value()).isEqualTo(-5);
        assertThat(ex.getMessage()).contains("-5");
    }

    @Test
    @DisplayName("InvalidNameException carries the field name and message")
    void invalidName_payloadAndMessage() {
        var ex = new InvalidNameException("tradeName");
        assertThat(ex.fieldName()).isEqualTo("tradeName");
        assertThat(ex.getMessage()).contains("tradeName");
    }

    @Test
    @DisplayName("InvalidVatNumberException carries no payload (post-ADR-006 null-args marker)")
    void invalidVatNumber_noPayload() {
        // Per ADR-006 §3.2: VatNumber no longer rejects malformed values, so the
        // exception exists only as a null-args marker. No country/value getters.
        var ex = new InvalidVatNumberException();
        assertThat(ex.getMessage())
                .contains("vatNumber")
                .contains("null");
    }

    @Test
    @DisplayName("InvalidCustomerException carries the field name and message")
    void invalidCustomer_payloadAndMessage() {
        var ex = new InvalidCustomerException("billingType");
        assertThat(ex.fieldName()).isEqualTo("billingType");
        assertThat(ex.getMessage()).contains("billingType");
    }
}