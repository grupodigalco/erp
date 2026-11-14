package com.digalco.erp.purchase.application.mapper;

import static com.digalco.erp.purchase.application.PurchaseNoteCommandFixtures.aCommand;
import static com.digalco.erp.purchase.application.PurchaseNoteCommandFixtures.aLine;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.purchase.application.dto.PurchaseNoteCommand;
import com.digalco.erp.purchase.domain.exception.InvalidPurchaseNoteException;
import com.digalco.erp.purchase.domain.exception.InvalidPurchaseNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.billing.BillingSeries;
import com.digalco.erp.shared.domain.valueobjects.fiscal.InvalidExerciseException;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("PurchaseNoteCommandMapper (construction policy of the purchase note aggregate)")
class PurchaseNoteCommandMapperTest {

    @Test
    @DisplayName("the validated construction builds the whole aggregate")
    void validated_construction_builds_the_whole_aggregate() {
        var note = PurchaseNoteCommandMapper.toDomain(aCommand(),
                PurchaseNoteCommandMapper.Construction.VALIDATED);

        assertThat(note.series()).isEqualTo(BillingSeries.MAIN);
        assertThat(note.id().exercise().value()).isEqualTo(2026);
        assertThat(note.id().number().value()).isEqualTo(42);
        assertThat(note.provider().code().value()).isEqualTo(42);
        assertThat(note.provider().tradeName().value()).isEqualTo("Proveedor Uno");
        assertThat(note.paymentMethod().paymentMethod().value())
                .as("the domain carries the NAME of the payment method, never the catalogue code")
                .isEqualTo("Contado");
        assertThat(note.totals().total().value()).isEqualByComparingTo("36.30");
        assertThat(note.taxConfiguration().vatRegime().code()).isEqualTo("R1");
        assertThat(note.currency().currency().name()).isEqualTo("EUR");
        assertThat(note.lines()).hasSize(1);
        assertThat(note.lines().get(0).sku().value()).isEqualTo("ART-1");
        assertThat(note.lines().get(0).vatType()).isEqualTo(ProductVatType.STANDARD);
    }

    @Test
    @DisplayName("the validated construction rejects a note without lines")
    void validated_construction_rejects_a_note_without_lines() {
        PurchaseNoteCommand command = new PurchaseNoteCommand(
                aCommand().exercise(), aCommand().series(), aCommand().number(), aCommand().dates(),
                aCommand().references(), aCommand().provider(), null, aCommand().paymentMethod(), null,
                aCommand().taxConfiguration(), aCommand().totals(), null, aCommand().observations(),
                aCommand().currency(), List.of());

        assertThatThrownBy(() -> PurchaseNoteCommandMapper.toDomain(command,
                PurchaseNoteCommandMapper.Construction.VALIDATED))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("must contain at least one line");
    }

    @Test
    @DisplayName("the bypass construction keeps a note whose breakdown does not match its lines")
    void bypass_construction_keeps_a_note_whose_breakdown_does_not_match_its_lines() {
        PurchaseNoteCommand command = new PurchaseNoteCommand(
                aCommand().exercise(), aCommand().series(), aCommand().number(), aCommand().dates(),
                aCommand().references(), aCommand().provider(), null, aCommand().paymentMethod(), null,
                aCommand().taxConfiguration(),
                new PurchaseNoteCommand.Totals(new BigDecimal("99.00"), new BigDecimal("6.30"),
                        new BigDecimal("0.00"), new BigDecimal("105.30"),
                        List.of(new PurchaseNoteCommand.BreakdownLine("STANDARD", new BigDecimal("21.00"),
                                new BigDecimal("99.00"), new BigDecimal("6.30"), new BigDecimal("105.30")))),
                null, aCommand().observations(), aCommand().currency(), List.of(aLine()));

        var note = PurchaseNoteCommandMapper.toDomain(command, PurchaseNoteCommandMapper.Construction.BYPASS);

        assertThat(note.totals().taxableBase().value()).isEqualByComparingTo("99.00");
        assertThat(note.lines()).hasSize(1);
    }

    @Test
    @DisplayName("an absent order date is rejected in both constructions")
    void an_absent_order_date_is_rejected_in_both_constructions() {
        PurchaseNoteCommand command = new PurchaseNoteCommand(
                aCommand().exercise(), aCommand().series(), aCommand().number(),
                new PurchaseNoteCommand.Dates(aCommand().dates().issueDate(), null, null),
                aCommand().references(), aCommand().provider(), null, aCommand().paymentMethod(), null,
                aCommand().taxConfiguration(), aCommand().totals(), null, aCommand().observations(),
                aCommand().currency(), List.of(aLine()));

        for (PurchaseNoteCommandMapper.Construction construction : PurchaseNoteCommandMapper.Construction.values()) {
            assertThatThrownBy(() -> PurchaseNoteCommandMapper.toDomain(command, construction))
                    .isInstanceOf(InvalidPurchaseNoteException.class)
                    .hasMessageContaining("dates.orderDate");
        }
    }

    @Test
    @DisplayName("an invalid exercise is rejected in both constructions")
    void an_invalid_exercise_is_rejected_in_both_constructions() {
        PurchaseNoteCommand command = new PurchaseNoteCommand(
                5, aCommand().series(), aCommand().number(), aCommand().dates(), aCommand().references(),
                aCommand().provider(), null, aCommand().paymentMethod(), null, aCommand().taxConfiguration(),
                aCommand().totals(), null, aCommand().observations(), aCommand().currency(), List.of(aLine()));

        for (PurchaseNoteCommandMapper.Construction construction : PurchaseNoteCommandMapper.Construction.values()) {
            assertThatThrownBy(() -> PurchaseNoteCommandMapper.toDomain(command, construction))
                    .isInstanceOf(InvalidExerciseException.class);
        }
    }

    @Test
    @DisplayName("an unknown billing series is a malformed payload")
    void an_unknown_billing_series_is_a_malformed_payload() {
        PurchaseNoteCommand command = new PurchaseNoteCommand(
                aCommand().exercise(), "NOT_A_SERIES", aCommand().number(), aCommand().dates(),
                aCommand().references(), aCommand().provider(), null, aCommand().paymentMethod(), null,
                aCommand().taxConfiguration(), aCommand().totals(), null, aCommand().observations(),
                aCommand().currency(), List.of(aLine()));

        assertThatThrownBy(() -> PurchaseNoteCommandMapper.toDomain(command,
                PurchaseNoteCommandMapper.Construction.VALIDATED))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("unknown value");
    }

    @Test
    @DisplayName("an unknown VAT category is a malformed payload")
    void an_unknown_vat_category_is_a_malformed_payload() {
        PurchaseNoteCommand command = new PurchaseNoteCommand(
                aCommand().exercise(), aCommand().series(), aCommand().number(), aCommand().dates(),
                aCommand().references(), aCommand().provider(), null, aCommand().paymentMethod(), null,
                aCommand().taxConfiguration(), aCommand().totals(), null, aCommand().observations(),
                aCommand().currency(),
                List.of(new PurchaseNoteCommand.Line(1, "ART-1", "Materia prima", new BigDecimal("1.500"),
                        new BigDecimal("2.000"), -1, aLine().pricing(),
                        new PurchaseNoteCommand.TaxInfo("NOT_A_CATEGORY", new BigDecimal("21.00")),
                        List.of(), List.of())));

        assertThatThrownBy(() -> PurchaseNoteCommandMapper.toDomain(command,
                PurchaseNoteCommandMapper.Construction.VALIDATED))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("unknown value");
    }

    @Test
    @DisplayName("an unknown currency is a malformed payload")
    void an_unknown_currency_is_a_malformed_payload() {
        PurchaseNoteCommand command = new PurchaseNoteCommand(
                aCommand().exercise(), aCommand().series(), aCommand().number(), aCommand().dates(),
                aCommand().references(), aCommand().provider(), null, aCommand().paymentMethod(), null,
                aCommand().taxConfiguration(), aCommand().totals(), null, aCommand().observations(),
                new PurchaseNoteCommand.Currency("XXX", null), List.of(aLine()));

        assertThatThrownBy(() -> PurchaseNoteCommandMapper.toDomain(command,
                PurchaseNoteCommandMapper.Construction.VALIDATED))
                .isInstanceOf(InvalidPurchaseNoteValueException.class)
                .hasMessageContaining("unknown value");
    }
}
