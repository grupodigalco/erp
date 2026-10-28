package com.digalco.erp.sales.note.domain.entities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.valueobjects.BillingSeries;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentDates;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentNotes;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentVatRates;
import com.digalco.erp.sales.note.domain.valueobjects.Exercise;
import com.digalco.erp.sales.note.domain.valueobjects.NoteNumber;
import com.digalco.erp.sales.note.domain.valueobjects.NoteReference;
import com.digalco.erp.sales.note.domain.valueobjects.NoteText;
import com.digalco.erp.sales.note.domain.valueobjects.References;
import com.digalco.erp.sales.note.domain.valueobjects.SalesCustomer;
import com.digalco.erp.sales.note.domain.valueobjects.TaxConfiguration;
import com.digalco.erp.sales.note.domain.valueobjects.VatExemption;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SalesNoteTest {

    private static Exercise exercise() {
        return Exercise.create(2024);
    }

    private static NoteNumber number() {
        return NoteNumber.create(15);
    }

    private static SalesCustomer customer() {
        return SalesCustomer.create(Code.create(7), TradeName.create("Acme"));
    }

    private static TaxConfiguration taxConfiguration() {
        return TaxConfiguration.create(VatRegime.of("ES"), VatExemption.NONE,
                DocumentVatRates.create(new LinkedHashMap<>()), null);
    }

    private static DocumentDates dates(LocalDate orderDate) {
        return DocumentDates.create(null, null, Date.of(orderDate));
    }

    private static References references() {
        return References.create(NoteReference.create("ORD-1"), NoteReference.create("CUST-1"),
                NoteReference.create("WEB-1"));
    }

    private static DocumentNotes notes() {
        return DocumentNotes.create(NoteText.create("public"), NoteText.create("internal"));
    }

    private static SalesNote create(Exercise exercise,
                                    BillingSeries series,
                                    NoteNumber number,
                                    DocumentDates dates,
                                    References references,
                                    DocumentNotes notes,
                                    SalesCustomer customer,
                                    TaxConfiguration taxConfiguration) {
        return SalesNote.create(exercise, series, number, dates, references, customer, null,
                BillingType.MONTHLY, taxConfiguration, null, notes, null);
    }

    private static SalesNote validNote(LocalDate orderDate) {
        return create(exercise(), BillingSeries.MAIN, number(), dates(orderDate), references(), notes(),
                customer(), taxConfiguration());
    }

    @Test
    @DisplayName("create with the mandatory sub value objects exposes them through the accessors")
    void create_with_mandatory_sub_value_objects_exposes_them_through_accessors() {
        SalesNote note = validNote(LocalDate.of(2024, 1, 15));

        assertThat(note.exercise()).isEqualTo(exercise());
        assertThat(note.series()).isEqualTo(BillingSeries.MAIN);
        assertThat(note.number()).isEqualTo(number());
        assertThat(note.dates()).isEqualTo(dates(LocalDate.of(2024, 1, 15)));
        assertThat(note.references()).isEqualTo(references());
        assertThat(note.notes()).isEqualTo(notes());
        assertThat(note.customer()).isEqualTo(customer());
        assertThat(note.paymentMethod()).isNull();
        assertThat(note.billingType()).isEqualTo(BillingType.MONTHLY);
        assertThat(note.taxConfiguration()).isEqualTo(taxConfiguration());
        assertThat(note.shippingDetails()).isNull();
    }

    @Test
    @DisplayName("create with a null exercise is rejected")
    void create_with_null_exercise_is_rejected() {
        assertThatThrownBy(() -> create(null, BillingSeries.MAIN, number(), dates(LocalDate.of(2024, 1, 15)),
                references(), notes(), customer(), taxConfiguration()))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("exercise");
    }

    @Test
    @DisplayName("create with a null series is rejected")
    void create_with_null_series_is_rejected() {
        assertThatThrownBy(() -> create(exercise(), null, number(), dates(LocalDate.of(2024, 1, 15)),
                references(), notes(), customer(), taxConfiguration()))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("series");
    }

    @Test
    @DisplayName("create with a null number is rejected")
    void create_with_null_number_is_rejected() {
        assertThatThrownBy(() -> create(exercise(), BillingSeries.MAIN, null, dates(LocalDate.of(2024, 1, 15)),
                references(), notes(), customer(), taxConfiguration()))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("number");
    }

    @Test
    @DisplayName("create with a null dates is rejected")
    void create_with_null_dates_is_rejected() {
        assertThatThrownBy(() -> create(exercise(), BillingSeries.MAIN, number(), null,
                references(), notes(), customer(), taxConfiguration()))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("dates");
    }

    @Test
    @DisplayName("create with a null references is rejected")
    void create_with_null_references_is_rejected() {
        assertThatThrownBy(() -> create(exercise(), BillingSeries.MAIN, number(), dates(LocalDate.of(2024, 1, 15)),
                null, notes(), customer(), taxConfiguration()))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("references");
    }

    @Test
    @DisplayName("create with a null notes is rejected")
    void create_with_null_notes_is_rejected() {
        assertThatThrownBy(() -> create(exercise(), BillingSeries.MAIN, number(), dates(LocalDate.of(2024, 1, 15)),
                references(), null, customer(), taxConfiguration()))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("notes");
    }

    @Test
    @DisplayName("create with a null customer is rejected")
    void create_with_null_customer_is_rejected() {
        assertThatThrownBy(() -> create(exercise(), BillingSeries.MAIN, number(), dates(LocalDate.of(2024, 1, 15)),
                references(), notes(), null, taxConfiguration()))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("customer");
    }

    @Test
    @DisplayName("create with a null tax configuration is rejected")
    void create_with_null_tax_configuration_is_rejected() {
        assertThatThrownBy(() -> create(exercise(), BillingSeries.MAIN, number(), dates(LocalDate.of(2024, 1, 15)),
                references(), notes(), customer(), null))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("taxConfiguration");
    }

    @Test
    @DisplayName("create accepts null optional fields")
    void create_accepts_null_optional_fields() {
        DocumentDates dates = DocumentDates.create(null, null, Date.of(LocalDate.of(2024, 1, 15)));

        SalesNote note = SalesNote.create(exercise(), BillingSeries.MAIN, number(), dates,
                References.empty(), customer(), null, null, taxConfiguration(), null,
                DocumentNotes.empty(), null);

        assertThat(note.dates().issueDate()).isNull();
        assertThat(note.dates().deliveryDate()).isNull();
        assertThat(note.paymentMethod()).isNull();
        assertThat(note.billingType()).isNull();
        assertThat(note.shippingDetails()).isNull();
        assertThat(note.currency()).isNull();
    }

    @Test
    @DisplayName("two notes with the same business key are equal and share the hash code")
    void two_notes_with_same_business_key_are_equal() {
        SalesNote first = validNote(LocalDate.of(2024, 1, 15));
        SalesNote second = validNote(LocalDate.of(2024, 2, 20));

        assertThat(first).isEqualTo(second);
        assertThat(first.hashCode()).isEqualTo(second.hashCode());
    }

    @Test
    @DisplayName("a note with a different number is not equal")
    void note_with_different_number_is_not_equal() {
        SalesNote first = validNote(LocalDate.of(2024, 1, 15));
        SalesNote second = create(exercise(), BillingSeries.MAIN, NoteNumber.create(16),
                dates(LocalDate.of(2024, 1, 15)), references(), notes(), customer(), taxConfiguration());

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    @DisplayName("the toString of a bypass built note does not fail on null fields")
    void toString_of_bypass_built_note_does_not_fail_on_null_fields() {
        SalesNote note = new SalesNote(null, null, null, null, null, null, null, null, null, null, null,
                null);

        assertThat(note.toString()).contains("SalesNote{");
    }
}
