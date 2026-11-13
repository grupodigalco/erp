package com.digalco.erp.sales.note.infrastructure.erp.wingest.adapter;

import com.digalco.erp.sales.note.application.usecase.SalesNotePaymentDaysExceededException;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.payment.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("WingestSalesNotePaymentDaysValidator (the Wingest payment-day column pair holds at most two days)")
class WingestSalesNotePaymentDaysValidatorTest {

    @Test
    @DisplayName("a note without payment days is accepted")
    void noteWithoutPaymentDays_isAccepted() {
        SalesNote note = aNote(aPaymentMethod(null));

        assertThatCode(() -> WingestSalesNotePaymentDaysValidator.validate(note)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("a note without a payment method is accepted")
    void noteWithoutPaymentMethod_isAccepted() {
        SalesNote note = aNote(null);

        assertThatCode(() -> WingestSalesNotePaymentDaysValidator.validate(note)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("a note with one payment day is accepted")
    void noteWithOnePaymentDay_isAccepted() {
        SalesNote note = aNote(aPaymentMethod(List.of(10)));

        assertThatCode(() -> WingestSalesNotePaymentDaysValidator.validate(note)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("a note with two payment days is accepted")
    void noteWithTwoPaymentDays_isAccepted() {
        SalesNote note = aNote(aPaymentMethod(List.of(10, 20)));

        assertThatCode(() -> WingestSalesNotePaymentDaysValidator.validate(note)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("a note with three payment days is rejected naming the count")
    void noteWithThreePaymentDays_isRejectedNamingTheCount() {
        SalesNote note = aNote(aPaymentMethod(List.of(10, 20, 30)));

        assertThatThrownBy(() -> WingestSalesNotePaymentDaysValidator.validate(note))
                .isInstanceOf(SalesNotePaymentDaysExceededException.class)
                .hasMessageContaining("3");
    }

    @Test
    @DisplayName("a note with five payment days is rejected naming the count")
    void noteWithFivePaymentDays_isRejectedNamingTheCount() {
        SalesNote note = aNote(aPaymentMethod(List.of(5, 10, 15, 20, 25)));

        assertThatThrownBy(() -> WingestSalesNotePaymentDaysValidator.validate(note))
                .isInstanceOf(SalesNotePaymentDaysExceededException.class)
                .hasMessageContaining("5");
    }

    private static PaymentMethod aPaymentMethod(List<Integer> rawDays) {
        return PaymentMethod.create(
                PaymentMethodName.create("Transferencia"),
                rawDays == null ? null : PaymentDays.of(rawDays),
                PaymentIntervalDays.create(30),
                NumberOfPayments.create(3));
    }

    private static SalesNote aNote(PaymentMethod paymentMethod) {
        return new SalesNote(new SalesNoteId(null, null), null, null, null, null, Optional.empty(), paymentMethod,
                BillingType.MONTHLY,
                null, null, null, null, null, List.of());
    }
}
