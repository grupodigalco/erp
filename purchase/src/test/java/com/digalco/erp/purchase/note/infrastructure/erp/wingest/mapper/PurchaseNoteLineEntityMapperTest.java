package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper;

import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteLineEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("PurchaseNoteLineEntityMapper — the mapping of the line of the purchase note")
class PurchaseNoteLineEntityMapperTest {

    private static final int LINE_ID = 1;

    @Test
    @DisplayName("The SKU of the line travels in CODART")
    void toEntity_writes_the_sku_of_the_line_in_codart() {
        PurchaseNoteLineEntity entity = aLineEntity();

        assertThat(entity.getItem().getCodart()).isEqualTo("ART-1");
    }

    @Test
    @DisplayName("The description of the line travels in DESMOD")
    void toEntity_writes_the_description_of_the_line_in_desmod() {
        PurchaseNoteLineEntity entity = aLineEntity();

        assertThat(entity.getItem().getDesmod()).isEqualTo("Producto 1");
    }

    @Test
    @DisplayName("The quantity of the line travels in CANPED and CANSER")
    void toEntity_writes_the_quantity_of_the_line_in_canped_and_canser() {
        PurchaseNoteLineEntity entity = aLineEntity();

        assertThat(entity.getItem().getCanped()).isEqualByComparingTo("2.000000");
        assertThat(entity.getItem().getCanser()).isEqualByComparingTo("2.000000");
    }

    @Test
    @DisplayName("The domain of purchase carries no warehouse, so the column travels empty")
    void toEntity_writes_an_empty_warehouse_code() {
        PurchaseNoteLineEntity entity = aLineEntity();

        assertThat(entity.getItem().getCodalm()).isEmpty();
    }

    @Test
    @DisplayName("The unit price and the unit cost of the line travel in the base currency columns")
    void toEntity_writes_the_amounts_of_the_line_in_the_base_currency_columns() {
        PurchaseNoteLineEntity entity = aLineEntity();

        assertThat(entity.getPricing().getPre()).isEqualByComparingTo("15.000000");
        assertThat(entity.getPricing().getPrecos()).isEqualByComparingTo("10.000000");
        assertThat(entity.getPricing().getSubtot()).isEqualByComparingTo("30.000000");
    }

    @Test
    @DisplayName("The VAT category of the line travels in TIPIVAART")
    void toEntity_writes_the_vat_category_of_the_line_in_tipivaart() {
        PurchaseNoteLineEntity entity = aLineEntity();

        assertThat(entity.getPricing().getTipivaart()).isEqualTo("N");
    }

    @Test
    @DisplayName("A line without a discount travels a zero percentage in TANDTO")
    void toEntity_writes_a_zero_discount_without_a_discount() {
        PurchaseNoteLineEntity entity = aLineEntity();

        assertThat(entity.getPricing().getTandto()).isEqualByComparingTo("0.00");
    }

    @Test
    @DisplayName("The serial numbers of the line travel in the SERIE column separated by commas")
    void toEntity_writes_the_serial_numbers_of_the_line_in_serie() {
        PurchaseNote note = PurchaseNoteMapperFixtures.aNote();
        PurchaseNoteLineEntity entity = PurchaseNoteLineEntityMapper.toEntity(
                PurchaseNoteMapperFixtures.aLineWithSerialNumbers(), note, LINE_ID);

        assertThat(entity.getTraceability().getSerie()).isEqualTo("SN-1,SN-2");
    }

    @Test
    @DisplayName("The weight of the line travels in the PESO column of the line")
    void toEntity_writes_the_weight_of_the_line_in_peso() {
        PurchaseNoteLineEntity entity = aLineEntity();

        assertThat(entity.getLogistics().getPeso()).isEqualByComparingTo("1.500000");
    }

    @Test
    @DisplayName("The domain carries no volume of the line, so the column travels as zero")
    void toEntity_writes_the_volume_of_the_line_as_zero() {
        PurchaseNoteLineEntity entity = aLineEntity();

        assertThat(entity.getLogistics().getVol()).isEqualByComparingTo("0.000000");
    }

    @Test
    @DisplayName("The issue date of the note travels in the FECENT column of the line")
    void toEntity_writes_the_issue_date_of_the_note_in_fecent() {
        PurchaseNoteLineEntity entity = aLineEntity();

        assertThat(entity.getLogistics().getFecent()).isEqualTo(LocalDateTime.of(2026, 3, 1, 0, 0));
    }

    @Test
    @DisplayName("A euro line writes its foreign currency columns in zero")
    void toEntity_writes_the_foreign_currency_columns_of_a_euro_line_in_zero() {
        PurchaseNoteLineEntity entity = aLineEntity();

        assertThat(entity.getTraceability().getPrediv()).isEqualByComparingTo("0.000000");
        assertThat(entity.getTraceability().getSubtotdiv()).isEqualByComparingTo("0.000000");
        assertThat(entity.getTraceability().getPunverdiv()).isEqualByComparingTo("0.000000");
    }

    @Test
    @DisplayName("A foreign currency line writes its amounts divided in the base currency columns")
    void toEntity_writes_the_amounts_of_a_foreign_line_divided_in_the_base_columns() {
        PurchaseNote note = PurchaseNoteMapperFixtures.aUsdNote();
        PurchaseNoteLineEntity entity = PurchaseNoteLineEntityMapper.toEntity(note.lines().get(0), note, LINE_ID);

        assertThat(entity.getPricing().getPre()).isEqualByComparingTo("12.000000");
        assertThat(entity.getPricing().getPrecos()).isEqualByComparingTo("8.000000");
        assertThat(entity.getPricing().getSubtot()).isEqualByComparingTo("24.000000");
    }

    @Test
    @DisplayName("A foreign currency line writes its amounts in the foreign currency columns")
    void toEntity_writes_the_amounts_of_a_foreign_line_in_the_foreign_currency_columns() {
        PurchaseNote note = PurchaseNoteMapperFixtures.aUsdNote();
        PurchaseNoteLineEntity entity = PurchaseNoteLineEntityMapper.toEntity(note.lines().get(0), note, LINE_ID);

        assertThat(entity.getTraceability().getPrediv()).isEqualByComparingTo("15.000000");
        assertThat(entity.getTraceability().getSubtotdiv()).isEqualByComparingTo("30.000000");
    }

    // ====================================================================
    // the rehydration of the line
    // ====================================================================

    @Test
    @DisplayName("The rehydrated line carries the SKU, the description and the quantity of the row")
    void toDomain_rehydrates_the_item_of_the_line() {
        PurchaseNoteLine line = aRehydratedLine();

        assertThat(line.sku().value()).isEqualTo("ART-1");
        assertThat(line.description().value()).isEqualTo("Producto 1");
        assertThat(line.quantity().value()).isEqualByComparingTo("2.000000");
    }

    @Test
    @DisplayName("The rehydrated line carries the amounts of the row")
    void toDomain_rehydrates_the_amounts_of_the_line() {
        PurchaseNoteLine line = aRehydratedLine();

        assertThat(line.pricing().unitPrice().value()).isEqualByComparingTo("15.00");
        assertThat(line.pricing().unitCost().value()).isEqualByComparingTo("10.00");
        assertThat(line.pricing().lineTotal().value()).isEqualByComparingTo("30.00");
    }

    @Test
    @DisplayName("The rehydrated line carries the weight of the row")
    void toDomain_rehydrates_the_weight_of_the_line() {
        PurchaseNoteLine line = aRehydratedLine();

        assertThat(line.weight().kilograms()).isEqualByComparingTo("1.500");
    }

    @Test
    @DisplayName("The rehydrated line carries the VAT category of the row")
    void toDomain_rehydrates_the_vat_category_of_the_line() {
        PurchaseNoteLine line = aRehydratedLine();

        assertThat(line.taxInfo().vatType().name()).isEqualTo("STANDARD");
    }

    @Test
    @DisplayName("The rehydrated line carries no batch allocations because the ERP has no column for them")
    void toDomain_rehydrates_no_batch_allocations() {
        PurchaseNoteLine line = aRehydratedLine();

        assertThat(line.batches()).isEmpty();
    }

    @Test
    @DisplayName("The rehydrated line of a foreign currency note carries its amounts in the document currency")
    void toDomain_rehydrates_the_amounts_of_a_foreign_line_in_the_document_currency() {
        PurchaseNote note = PurchaseNoteMapperFixtures.aUsdNote();
        PurchaseNoteLineEntity entity = PurchaseNoteLineEntityMapper.toEntity(note.lines().get(0), note, LINE_ID);

        PurchaseNoteLine line = PurchaseNoteLineEntityMapper.toDomain(entity,
                note.currency().currency(), note.currency().exchangeRate().rate(), null);

        assertThat(line.pricing().unitPrice().value()).isEqualByComparingTo("15.00");
        assertThat(line.pricing().unitPrice().currency().name()).isEqualTo("USD");
        assertThat(line.pricing().lineTotal().value()).isEqualByComparingTo("30.00");
    }

    @Test
    @DisplayName("The rehydrated line carries the VAT rate of the header for its VAT category")
    void toDomain_rehydrates_the_vat_rate_of_the_line_from_the_header() {
        PurchaseNote note = PurchaseNoteMapperFixtures.aNote();
        PurchaseNoteLineEntity entity = PurchaseNoteLineEntityMapper.toEntity(note.lines().get(0), note, LINE_ID);

        PurchaseNoteLine line = PurchaseNoteLineEntityMapper.toDomain(entity,
                note.currency().currency(), note.currency().exchangeRate().rate(),
                PurchaseNoteMapperFixtures.taxConfiguration());

        assertThat(line.taxInfo().vatRate().value()).isEqualByComparingTo("21.00");
    }

    @Test
    @DisplayName("The rehydrated line tolerates the semicolon of the legacy serial separator")
    void toDomain_rehydrates_the_serial_numbers_of_the_legacy_separator() {
        PurchaseNoteLineEntity entity = aLineEntity();
        entity.getTraceability().setSerie("SN-1;SN-2");

        PurchaseNoteLine line = PurchaseNoteLineEntityMapper.toDomain(entity,
                PurchaseNoteMapperFixtures.aNote().currency().currency(),
                BigDecimal.ONE, null);

        assertThat(line.serialNumbers()).hasSize(2);
        assertThat(line.serialNumbers().get(0).value()).isEqualTo("SN-1");
    }

    private static PurchaseNoteLineEntity aLineEntity() {
        PurchaseNote note = PurchaseNoteMapperFixtures.aNote();
        return PurchaseNoteLineEntityMapper.toEntity(note.lines().get(0), note, LINE_ID);
    }

    private static PurchaseNoteLine aRehydratedLine() {
        PurchaseNote note = PurchaseNoteMapperFixtures.aNote();
        return PurchaseNoteLineEntityMapper.toDomain(aLineEntity(),
                note.currency().currency(), note.currency().exchangeRate().rate(), null);
    }
}
