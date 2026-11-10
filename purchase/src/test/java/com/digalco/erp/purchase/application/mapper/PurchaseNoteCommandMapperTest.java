package com.digalco.erp.purchase.application.mapper;

import com.digalco.erp.purchase.application.dto.PurchaseNoteCommand;
import com.digalco.erp.purchase.application.dto.PurchaseNoteLineCommand;
import com.digalco.erp.purchase.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.purchase.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.fiscal.InvalidExerciseException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("PurchaseNoteCommandMapper (construction policy of the purchase note aggregate)")
class PurchaseNoteCommandMapperTest {

    @Test
    @DisplayName("the validated construction rejects a taxable base that does not match the sum of the lines")
    void validated_construction_rejects_an_inconsistent_taxable_base() {
        PurchaseNoteCommand command = aCommandWithTaxableBase(new BigDecimal("99.00"));

        assertThatThrownBy(() -> PurchaseNoteCommandMapper.toDomain(command,
                PurchaseNoteCommandMapper.Construction.VALIDATED))
                .isInstanceOf(InvalidPurchaseNoteException.class)
                .hasMessageContaining("does not match the sum of its lines");
    }

    @Test
    @DisplayName("the bypass construction keeps a taxable base that does not match the sum of the lines")
    void bypass_construction_keeps_an_inconsistent_taxable_base() {
        PurchaseNoteCommand command = aCommandWithTaxableBase(new BigDecimal("99.00"));

        var note = PurchaseNoteCommandMapper.toDomain(command, PurchaseNoteCommandMapper.Construction.BYPASS);

        assertThat(note.taxableBase().value()).isEqualByComparingTo("99.00");
        assertThat(note.lines()).hasSize(1);
    }

    @Test
    @DisplayName("both constructions reject a null issue date with the same message")
    void both_constructions_reject_a_null_issue_date_with_the_same_message() {
        PurchaseNoteCommand command = new PurchaseNoteCommand(
                2026,
                42,
                null,
                42,
                "C1",
                new BigDecimal("30.00"),
                new BigDecimal("6.30"),
                new BigDecimal("36.30"),
                List.of(new PurchaseNoteLineCommand(1, "ART-1", new BigDecimal("2.000000"),
                        new BigDecimal("15.00"), new BigDecimal("30.00"), "raw material")));

        for (PurchaseNoteCommandMapper.Construction construction : PurchaseNoteCommandMapper.Construction.values()) {
            assertThatThrownBy(() -> PurchaseNoteCommandMapper.toDomain(command, construction))
                    .isInstanceOf(InvalidPurchaseNoteValueException.class)
                    .hasMessage("purchase note issueDate must not be null");
        }
    }

    @Test
    @DisplayName("a null issue date wins over an invalid exercise in both constructions")
    void a_null_issue_date_wins_over_an_invalid_exercise_in_both_constructions() {
        PurchaseNoteCommand command = new PurchaseNoteCommand(
                5,
                42,
                null,
                42,
                "C1",
                new BigDecimal("30.00"),
                new BigDecimal("6.30"),
                new BigDecimal("36.30"),
                List.of(new PurchaseNoteLineCommand(1, "ART-1", new BigDecimal("2.000000"),
                        new BigDecimal("15.00"), new BigDecimal("30.00"), "raw material")));

        for (PurchaseNoteCommandMapper.Construction construction : PurchaseNoteCommandMapper.Construction.values()) {
            assertThatThrownBy(() -> PurchaseNoteCommandMapper.toDomain(command, construction))
                    .isInstanceOf(InvalidPurchaseNoteValueException.class)
                    .hasMessage("purchase note issueDate must not be null");
        }
    }

    @Test
    @DisplayName("an invalid exercise wins over the other value objects in both constructions")
    void an_invalid_exercise_wins_over_the_other_value_objects_in_both_constructions() {
        PurchaseNoteCommand command = new PurchaseNoteCommand(
                5,
                42,
                LocalDate.of(2026, 3, 1),
                42,
                " ",
                new BigDecimal("30.00"),
                new BigDecimal("6.30"),
                new BigDecimal("36.30"),
                List.of(new PurchaseNoteLineCommand(1, "ART-1", new BigDecimal("2.000000"),
                        new BigDecimal("15.00"), new BigDecimal("30.00"), "raw material")));

        for (PurchaseNoteCommandMapper.Construction construction : PurchaseNoteCommandMapper.Construction.values()) {
            assertThatThrownBy(() -> PurchaseNoteCommandMapper.toDomain(command, construction))
                    .isInstanceOf(InvalidExerciseException.class);
        }
    }

    @Test
    @DisplayName("a blank payment method wins over the aggregate invariants in both constructions")
    void a_blank_payment_method_wins_over_the_aggregate_invariants_in_both_constructions() {
        PurchaseNoteCommand command = new PurchaseNoteCommand(
                2026,
                42,
                LocalDate.of(2026, 3, 1),
                42,
                " ",
                new BigDecimal("99.00"),
                new BigDecimal("6.30"),
                new BigDecimal("36.30"),
                List.of());

        for (PurchaseNoteCommandMapper.Construction construction : PurchaseNoteCommandMapper.Construction.values()) {
            assertThatThrownBy(() -> PurchaseNoteCommandMapper.toDomain(command, construction))
                    .isInstanceOf(InvalidPurchaseNoteValueException.class)
                    .hasMessage("payment method code must not be blank");
        }
    }

    private static PurchaseNoteCommand aCommandWithTaxableBase(BigDecimal taxableBase) {
        return new PurchaseNoteCommand(
                2026,
                42,
                LocalDate.of(2026, 3, 1),
                42,
                "C1",
                taxableBase,
                new BigDecimal("6.30"),
                new BigDecimal("36.30"),
                List.of(new PurchaseNoteLineCommand(1, "ART-1", new BigDecimal("2.000000"),
                        new BigDecimal("15.00"), new BigDecimal("30.00"), "raw material")));
    }
}
