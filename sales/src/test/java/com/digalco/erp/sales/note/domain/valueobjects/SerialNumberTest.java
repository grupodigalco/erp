package com.digalco.erp.sales.note.domain.valueobjects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("SerialNumber value object")
class SerialNumberTest {

    @Test
    @DisplayName("create with a value returns the serial number")
    void create_with_a_value_returns_the_serial_number() {
        assertThat(SerialNumber.create("SN-001").value()).isEqualTo("SN-001");
    }

    @Test
    @DisplayName("create with a null value is rejected")
    void create_with_a_null_value_is_rejected() {
        assertThatThrownBy(() -> SerialNumber.create(null))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("serialNumber");
    }

    @Test
    @DisplayName("create with an empty value is rejected")
    void create_with_an_empty_value_is_rejected() {
        assertThatThrownBy(() -> SerialNumber.create(""))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not be empty");
    }

    @Test
    @DisplayName("create with a blank value is rejected")
    void create_with_a_blank_value_is_rejected() {
        assertThatThrownBy(() -> SerialNumber.create("   "))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not be empty");
    }

    @Test
    @DisplayName("create with a leading space is rejected")
    void create_with_a_leading_space_is_rejected() {
        assertThatThrownBy(() -> SerialNumber.create(" SN1"))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not contain whitespace");
    }

    @Test
    @DisplayName("create with an inner space is rejected")
    void create_with_an_inner_space_is_rejected() {
        assertThatThrownBy(() -> SerialNumber.create("SN 1"))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not contain whitespace");
    }

    @Test
    @DisplayName("create with a trailing space is rejected")
    void create_with_a_trailing_space_is_rejected() {
        assertThatThrownBy(() -> SerialNumber.create("SN1 "))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not contain whitespace");
    }

    @Test
    @DisplayName("create with a tabulator is rejected")
    void create_with_a_tabulator_is_rejected() {
        assertThatThrownBy(() -> SerialNumber.create("SN\t1"))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not contain whitespace");
    }

    @Test
    @DisplayName("create with a line feed is rejected")
    void create_with_a_line_feed_is_rejected() {
        assertThatThrownBy(() -> SerialNumber.create("SN\n1"))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not contain whitespace");
    }

    @Test
    @DisplayName("create with a comma is rejected")
    void create_with_a_comma_is_rejected() {
        assertThatThrownBy(() -> SerialNumber.create("SN-A,SN-B"))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not contain a comma or a semicolon");
    }

    @Test
    @DisplayName("create with a semicolon is rejected")
    void create_with_a_semicolon_is_rejected() {
        assertThatThrownBy(() -> SerialNumber.create("SN-A;SN-B"))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not contain a comma or a semicolon");
    }

    @Test
    @DisplayName("create with a single comma is rejected")
    void create_with_a_single_comma_is_rejected() {
        assertThatThrownBy(() -> SerialNumber.create(","))
                .isInstanceOf(InvalidSalesNoteValueException.class)
                .hasMessageContaining("must not contain a comma or a semicolon");
    }
}
