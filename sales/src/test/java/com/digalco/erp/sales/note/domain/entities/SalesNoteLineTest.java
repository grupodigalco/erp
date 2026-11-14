package com.digalco.erp.sales.note.domain.entities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.valueobjects.BatchNumber;
import com.digalco.erp.sales.note.domain.valueobjects.LineBatchAllocation;
import com.digalco.erp.sales.note.domain.valueobjects.LineCommercialPricing;
import com.digalco.erp.shared.domain.valueobjects.line.LineDescription;
import com.digalco.erp.sales.note.domain.valueobjects.LineDiscount;
import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import com.digalco.erp.sales.note.domain.valueobjects.LineRole;
import com.digalco.erp.sales.note.domain.valueobjects.LineTaxInfo;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import com.digalco.erp.sales.note.domain.valueobjects.SerialNumber;
import com.digalco.erp.sales.note.domain.valueobjects.VatRate;
import com.digalco.erp.sales.note.domain.valueobjects.WarrantyCoverage;
import com.digalco.erp.sales.note.domain.valueobjects.Weight;
import com.digalco.erp.shared.domain.valueobjects.fiscal.IntrastatCode;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("SalesNoteLine entity")
class SalesNoteLineTest {

    private static final LineHierarchy HIERARCHY = LineHierarchy.standalone(LineNumber.create(1));

    private static final ProductSku SKU = ProductSku.create("SKU-001");

    private static final LineDescription DESCRIPTION = LineDescription.create("Router WiFi 6");

    private static final Weight WEIGHT = Weight.create(new BigDecimal("1.500"));

    private static final Quantity QUANTITY = Quantity.create(new BigDecimal("2"));

    private static final WarrantyCoverage WARRANTY = WarrantyCoverage.none();

    private static final LineCommercialPricing PRICING = LineCommercialPricing.create(
            Amount.create(new BigDecimal("20.00"), Currency.EUR),
            Amount.create(new BigDecimal("50.00"), Currency.EUR),
            LineDiscount.none(), QUANTITY);

    private static final LineTaxInfo TAX_INFO = LineTaxInfo.create(ProductVatType.STANDARD,
            VatRate.create(new BigDecimal("21.00")));

    private static SalesNoteLine create(LineHierarchy hierarchy, ProductSku sku, LineDescription description,
                                        Weight weight, IntrastatCode intrastatCode, Quantity quantity,
                                        WarrantyCoverage warranty, LineCommercialPricing pricing,
                                        LineTaxInfo taxInfo) {
        return SalesNoteLine.create(hierarchy, sku, description, weight, intrastatCode, quantity, warranty,
                pricing, taxInfo, List.of(), List.of());
    }

    private static SalesNoteLine validLine() {
        return create(HIERARCHY, SKU, DESCRIPTION, WEIGHT, IntrastatCode.create("8412"), QUANTITY, WARRANTY,
                PRICING, TAX_INFO);
    }

    @Test
    @DisplayName("create exposes the delegated hierarchy values")
    void create_exposes_the_delegated_hierarchy_values() {
        SalesNoteLine line = validLine();

        assertThat(line.lineNumber()).isEqualTo(LineNumber.create(1));
        assertThat(line.role()).isEqualTo(LineRole.STANDALONE);
        assertThat(line.parentLineNumber()).isEmpty();
        assertThat(line.isMainComponent()).isFalse();
    }

    @Test
    @DisplayName("create exposes the delegated pricing and tax values")
    void create_exposes_the_delegated_pricing_and_tax_values() {
        SalesNoteLine line = validLine();

        assertThat(line.lineTotal()).isEqualTo(Amount.create(new BigDecimal("100.00"), Currency.EUR));
        assertThat(line.vatType()).isEqualTo(ProductVatType.STANDARD);
    }

    @Test
    @DisplayName("create keeps the intrastat code when it is present")
    void create_keeps_the_intrastat_code_when_it_is_present() {
        SalesNoteLine line = validLine();

        assertThat(line.intrastatCode()).contains(IntrastatCode.create("8412"));
    }

    @Test
    @DisplayName("create normalises a null intrastat code to an empty optional")
    void create_normalises_a_null_intrastat_code_to_an_empty_optional() {
        SalesNoteLine line = create(HIERARCHY, SKU, DESCRIPTION, WEIGHT, null, QUANTITY, WARRANTY, PRICING,
                TAX_INFO);

        assertThat(line.intrastatCode()).isEmpty();
    }

    @Test
    @DisplayName("create with a null hierarchy is rejected")
    void create_with_a_null_hierarchy_is_rejected() {
        assertThatThrownBy(() -> create(null, SKU, DESCRIPTION, WEIGHT, null, QUANTITY, WARRANTY, PRICING,
                TAX_INFO))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("hierarchy");
    }

    @Test
    @DisplayName("create with a null sku is rejected")
    void create_with_a_null_sku_is_rejected() {
        assertThatThrownBy(() -> create(HIERARCHY, null, DESCRIPTION, WEIGHT, null, QUANTITY, WARRANTY,
                PRICING, TAX_INFO))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("sku");
    }

    @Test
    @DisplayName("create with a null description is rejected")
    void create_with_a_null_description_is_rejected() {
        assertThatThrownBy(() -> create(HIERARCHY, SKU, null, WEIGHT, null, QUANTITY, WARRANTY, PRICING,
                TAX_INFO))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("description");
    }

    @Test
    @DisplayName("create with a null weight is rejected")
    void create_with_a_null_weight_is_rejected() {
        assertThatThrownBy(() -> create(HIERARCHY, SKU, DESCRIPTION, null, null, QUANTITY, WARRANTY, PRICING,
                TAX_INFO))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("weight");
    }

    @Test
    @DisplayName("create with a null quantity is rejected")
    void create_with_a_null_quantity_is_rejected() {
        assertThatThrownBy(() -> create(HIERARCHY, SKU, DESCRIPTION, WEIGHT, null, null, WARRANTY, PRICING,
                TAX_INFO))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("quantity");
    }

    @Test
    @DisplayName("create with a null warranty is rejected")
    void create_with_a_null_warranty_is_rejected() {
        assertThatThrownBy(() -> create(HIERARCHY, SKU, DESCRIPTION, WEIGHT, null, QUANTITY, null, PRICING,
                TAX_INFO))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("warranty");
    }

    @Test
    @DisplayName("create with a null pricing is rejected")
    void create_with_a_null_pricing_is_rejected() {
        assertThatThrownBy(() -> create(HIERARCHY, SKU, DESCRIPTION, WEIGHT, null, QUANTITY, WARRANTY, null,
                TAX_INFO))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("pricing");
    }

    @Test
    @DisplayName("create with a null tax info is rejected")
    void create_with_a_null_tax_info_is_rejected() {
        assertThatThrownBy(() -> create(HIERARCHY, SKU, DESCRIPTION, WEIGHT, null, QUANTITY, WARRANTY, PRICING,
                null))
                .isInstanceOf(InvalidSalesNoteException.class)
                .hasMessageContaining("taxInfo");
    }

    @Test
    @DisplayName("the canonical constructor accepts nulls without validating")
    void the_canonical_constructor_accepts_nulls_without_validating() {
        SalesNoteLine line = new SalesNoteLine(null, null, null, null, null, null, null, null, null, null, null);

        assertThat(line.hierarchy()).isNull();
        assertThat(line.intrastatCode()).isEmpty();
        assertThat(line.parentLineNumber()).isEmpty();
    }

    @Test
    @DisplayName("the canonical constructor keeps a null intrastat code as an empty optional")
    void the_canonical_constructor_keeps_a_null_intrastat_code_as_an_empty_optional() {
        SalesNoteLine line = new SalesNoteLine(HIERARCHY, SKU, DESCRIPTION, WEIGHT, null, QUANTITY, WARRANTY,
                PRICING, TAX_INFO, List.of(), List.of());

        assertThat(line.intrastatCode()).isEqualTo(Optional.empty());
    }

    @Test
    @DisplayName("the serial numbers of a line are a defensive copy of the source list")
    void the_serial_numbers_of_a_line_are_a_defensive_copy_of_the_source_list() {
        List<SerialNumber> source = new ArrayList<>(List.of(SerialNumber.create("SN-1"),
                SerialNumber.create("SN-2")));

        SalesNoteLine line = lineWithSerialNumbers(source);
        source.add(SerialNumber.create("SN-3"));

        assertThat(line.serialNumbers()).hasSize(2);
    }

    @Test
    @DisplayName("the serial numbers of a line are immutable")
    void the_serial_numbers_of_a_line_are_immutable() {
        SalesNoteLine line = lineWithSerialNumbers(new ArrayList<>(List.of(SerialNumber.create("SN-1"),
                SerialNumber.create("SN-2"))));

        assertThatThrownBy(() -> line.serialNumbers().add(SerialNumber.create("SN-3")))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("the batch allocations of a line are a defensive copy of the source list")
    void the_batch_allocations_of_a_line_are_a_defensive_copy_of_the_source_list() {
        List<LineBatchAllocation> source = new ArrayList<>(List.of(batch("BATCH-1", "2")));

        SalesNoteLine line = lineWithBatches(source);
        source.add(batch("BATCH-2", "2"));

        assertThat(line.batches()).hasSize(1);
    }

    @Test
    @DisplayName("the batch allocations of a line are immutable")
    void the_batch_allocations_of_a_line_are_immutable() {
        SalesNoteLine line = lineWithBatches(new ArrayList<>(List.of(batch("BATCH-1", "2"))));

        assertThatThrownBy(() -> line.batches().add(batch("BATCH-2", "2")))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    private static SalesNoteLine lineWithSerialNumbers(List<SerialNumber> serialNumbers) {
        return SalesNoteLine.create(HIERARCHY, SKU, DESCRIPTION, WEIGHT, null, QUANTITY, WARRANTY, PRICING,
                TAX_INFO, serialNumbers, List.of());
    }

    private static SalesNoteLine lineWithBatches(List<LineBatchAllocation> batches) {
        return SalesNoteLine.create(HIERARCHY, SKU, DESCRIPTION, WEIGHT, null, QUANTITY, WARRANTY, PRICING,
                TAX_INFO, List.of(), batches);
    }

    private static LineBatchAllocation batch(String batchNumber, String quantity) {
        return LineBatchAllocation.create(BatchNumber.create(batchNumber),
                Quantity.create(new BigDecimal(quantity)));
    }
}
