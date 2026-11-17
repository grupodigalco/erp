package com.digalco.erp.purchase.note.domain.model.vo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.purchase.note.domain.exception.InvalidPurchaseNoteValueException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("SerialNumber value object")
class SerialNumberTest {

    @Test
    @DisplayName("a serial number carries the code it was built with")
    void aSerialNumberCarriesTheCodeItWasBuiltWith() {
        assertThat(SerialNumber.create("SN-1").value()).isEqualTo("SN-1");
    }

    @Test
    @DisplayName("an absent serial number is rejected")
    void anAbsentSerialNumberIsRejected() {
        assertThatThrownBy(() -> SerialNumber.create(null))
                .isInstanceOf(InvalidPurchaseNoteException.class)
                .hasMessageContaining("serialNumber");
    }

    @Test
    @DisplayName("a serial number with a comma is rejected")
    void aSerialNumberWithACommaIsRejected() {
        assertThatThrownBy(() -> SerialNumber.create("SN-1,SN-2"))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must not contain a comma or a semicolon");
    }

    @Test
    @DisplayName("a serial number with a semicolon is rejected")
    void aSerialNumberWithASemicolonIsRejected() {
        assertThatThrownBy(() -> SerialNumber.create("SN-1;SN-2"))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must not contain a comma or a semicolon");
    }

    @Test
    @DisplayName("a serial number with a blank is rejected")
    void aSerialNumberWithABlankIsRejected() {
        assertThatThrownBy(() -> SerialNumber.create("SN 1"))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must not contain whitespace");
    }
}
