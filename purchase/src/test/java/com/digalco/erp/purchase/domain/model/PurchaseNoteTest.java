package com.digalco.erp.purchase.domain.model;

import com.digalco.erp.purchase.domain.model.vo.Channel;
import com.digalco.erp.purchase.domain.model.vo.MonetaryAmount;
import com.digalco.erp.purchase.domain.model.vo.PaymentMethodCode;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteNumber;
import com.digalco.erp.purchase.domain.model.vo.Quantity;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.fiscal.InvalidExerciseException;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.identity.InvalidCodeException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PurchaseNoteTest {

    @Test
    void purchase_note_id_keeps_the_four_digit_exercise_verbatim() {
        assertThat(PurchaseNoteId.create(2026, 7).exercise().value()).isEqualTo(2026);
    }

    @Test
    void purchase_note_id_keeps_the_two_digit_exercise_verbatim() {
        assertThat(PurchaseNoteId.create(26, 7).exercise().value()).isEqualTo(26);
    }

    @Test
    void purchase_note_id_rejects_an_exercise_with_three_digits() {
        assertThatThrownBy(() -> PurchaseNoteId.create(202, 7))
                .isInstanceOf(InvalidExerciseException.class);
    }

    @Test
    void purchase_note_id_rejects_a_null_exercise() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> PurchaseNoteId.create((Exercise) null, PurchaseNoteNumber.create(7)))
                .withMessage("purchase note id must have an exercise");
    }

    @Test
    void purchase_note_id_rejects_a_null_number() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> PurchaseNoteId.create(Exercise.create(26), null))
                .withMessage("purchase note id must have a number");
    }

    @Test
    void purchase_note_number_with_zero_is_rejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> PurchaseNoteNumber.create(0))
                .withMessage("purchase note number must be greater than 0");
    }

    @Test
    void purchase_note_number_with_negative_value_is_rejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> PurchaseNoteNumber.create(-1));
    }

    @Test
    void purchase_note_number_with_positive_value_is_accepted() {
        assertThat(PurchaseNoteNumber.create(7).value()).isEqualTo(7);
    }

    @Test
    void payment_method_code_with_blank_value_is_rejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> PaymentMethodCode.create(" "));
    }

    @Test
    void payment_method_code_longer_than_two_characters_is_rejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> PaymentMethodCode.create("ABC"));
    }

    @Test
    void channel_with_blank_value_is_rejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> Channel.create(" "));
    }

    @Test
    void channel_longer_than_two_characters_is_rejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> Channel.create("ABC"));
    }

    @Test
    void monetary_amount_plus_sums_two_amounts_at_scale_two() {
        MonetaryAmount amount = MonetaryAmount.create(new BigDecimal("10.005"))
                .plus(MonetaryAmount.create(new BigDecimal("2.00")));

        assertThat(amount.value()).isEqualByComparingTo(new BigDecimal("12.01"));
        assertThat(amount.value().scale()).isEqualTo(2);
    }

    @Test
    void monetary_amount_equality_is_scale_insensitive() {
        assertThat(MonetaryAmount.create(new BigDecimal("1.0")))
                .isEqualTo(MonetaryAmount.create(new BigDecimal("1.00")));
    }

    @Test
    void monetary_amount_with_null_value_is_rejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> MonetaryAmount.create(null));
    }

    @Test
    void quantity_equality_is_scale_insensitive() {
        assertThat(Quantity.create(new BigDecimal("2.0"))).isEqualTo(Quantity.create(new BigDecimal("2.000000")));
    }

    @Test
    void quantity_with_null_value_is_rejected() {
        assertThatIllegalArgumentException().isThrownBy(() -> Quantity.create(null));
    }

    @Test
    void purchase_note_with_flat_lines_exposes_its_components() {
        PurchaseNote note = validNote();

        assertThat(note.lines()).hasSize(2);
        assertThat(note.taxableBase().value()).isEqualByComparingTo(new BigDecimal("30.00"));
        assertThat(note.totalAmount().value()).isEqualByComparingTo(new BigDecimal("36.30"));
        assertThat(note.id().exercise().value()).isEqualTo(26);
        assertThat(note.id().number().value()).isEqualTo(7);
    }

    @Test
    void purchase_note_with_line_sum_different_from_taxable_base_is_rejected() {
        PurchaseNoteId id = PurchaseNoteId.create(26, 7);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> PurchaseNote.create(
                        id,
                        Channel.create("B"),
                        LocalDate.of(2026, 3, 1),
                        Code.create(42),
                        PaymentMethodCode.create("C1"),
                        MonetaryAmount.create(new BigDecimal("99.00")),
                        MonetaryAmount.create(new BigDecimal("12.00")),
                        MonetaryAmount.create(new BigDecimal("111.00")),
                        List.of(line(1, "10.00"), line(2, "20.00"))))
                .withMessageContaining("30.00")
                .withMessageContaining("99.00");
    }

    @Test
    void purchase_note_without_lines_is_rejected() {
        PurchaseNoteId id = PurchaseNoteId.create(26, 7);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> PurchaseNote.create(
                        id,
                        Channel.create("B"),
                        LocalDate.of(2026, 3, 1),
                        Code.create(42),
                        PaymentMethodCode.create("C1"),
                        MonetaryAmount.create(new BigDecimal("0.00")),
                        MonetaryAmount.create(new BigDecimal("0.00")),
                        MonetaryAmount.create(new BigDecimal("0.00")),
                        List.of()))
                .withMessage("a purchase note must have at least one line");
    }

    @Test
    void purchase_note_with_null_taxable_base_is_rejected() {
        PurchaseNoteId id = PurchaseNoteId.create(26, 7);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> PurchaseNote.create(
                        id,
                        Channel.create("B"),
                        LocalDate.of(2026, 3, 1),
                        Code.create(42),
                        PaymentMethodCode.create("C1"),
                        null,
                        MonetaryAmount.create(new BigDecimal("6.30")),
                        MonetaryAmount.create(new BigDecimal("36.30")),
                        List.of(line(1, "10.00"), line(2, "20.00"))))
                .withMessageContaining("taxableBase");
    }

    @Test
    void purchase_note_lines_are_copied_defensively_on_bypass_construction() {
        PurchaseNoteId id = PurchaseNoteId.create(26, 7);
        List<PurchaseNoteLine> mutable = new java.util.ArrayList<>(List.of(line(1, "10.00"), line(2, "20.00")));

        PurchaseNote note = new PurchaseNote(
                id,
                Channel.create("B"),
                LocalDate.of(2026, 3, 1),
                Code.create(42),
                PaymentMethodCode.create("C1"),
                MonetaryAmount.create(new BigDecimal("30.00")),
                MonetaryAmount.create(new BigDecimal("6.30")),
                MonetaryAmount.create(new BigDecimal("36.30")),
                mutable);
        mutable.clear();

        assertThat(note.lines()).hasSize(2);
    }

    @Test
    void provider_code_with_zero_is_rejected_by_the_canonical_code() {
        assertThatThrownBy(() -> Code.create(0)).isInstanceOf(InvalidCodeException.class);
    }

    @Test
    void purchase_notes_with_the_same_id_are_equal() {
        assertThat(validNote()).isEqualTo(validNote());
    }

    private PurchaseNoteLine line(int lineNumber, String taxableAmount) {
        return PurchaseNoteLine.create(
                lineNumber,
                "ART-1",
                Quantity.create(new BigDecimal("2.000000")),
                MonetaryAmount.create(new BigDecimal("15.00")),
                MonetaryAmount.create(new BigDecimal(taxableAmount)),
                "raw material");
    }

    private PurchaseNote validNote() {
        return PurchaseNote.create(
                PurchaseNoteId.create(26, 7),
                Channel.create("B"),
                LocalDate.of(2026, 3, 1),
                Code.create(42),
                PaymentMethodCode.create("C1"),
                MonetaryAmount.create(new BigDecimal("30.00")),
                MonetaryAmount.create(new BigDecimal("6.30")),
                MonetaryAmount.create(new BigDecimal("36.30")),
                List.of(line(1, "10.00"), line(2, "20.00")));
    }
}
