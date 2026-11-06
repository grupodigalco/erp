package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.sales.note.domain.valueobjects.BillingSeries;
import com.digalco.erp.sales.note.domain.valueobjects.Carrier;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentCurrency;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentDates;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentObservations;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentTotals;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentVatRates;
import com.digalco.erp.sales.note.domain.valueobjects.LineCommercialPricing;
import com.digalco.erp.sales.note.domain.valueobjects.LineDescription;
import com.digalco.erp.sales.note.domain.valueobjects.LineDiscount;
import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.sales.note.domain.valueobjects.LineNumber;
import com.digalco.erp.sales.note.domain.valueobjects.LineRole;
import com.digalco.erp.sales.note.domain.valueobjects.LineTaxInfo;
import com.digalco.erp.sales.note.domain.valueobjects.NoteNumber;
import com.digalco.erp.sales.note.domain.valueobjects.NoteReference;
import com.digalco.erp.sales.note.domain.valueobjects.PackageCount;
import com.digalco.erp.sales.note.domain.valueobjects.Quantity;
import com.digalco.erp.sales.note.domain.valueobjects.References;
import com.digalco.erp.sales.note.domain.valueobjects.SalesCustomer;
import com.digalco.erp.sales.note.domain.valueobjects.SerialNumber;
import com.digalco.erp.sales.note.domain.valueobjects.ShippingDetails;
import com.digalco.erp.sales.note.domain.valueobjects.TaxConfiguration;
import com.digalco.erp.sales.note.domain.valueobjects.Tracking;
import com.digalco.erp.sales.note.domain.valueobjects.VatBreakdownLine;
import com.digalco.erp.sales.note.domain.valueobjects.VatExemption;
import com.digalco.erp.sales.note.domain.valueobjects.VatRate;
import com.digalco.erp.sales.note.domain.valueobjects.WarrantyCoverage;
import com.digalco.erp.sales.note.domain.valueobjects.WarrantyType;
import com.digalco.erp.sales.note.domain.valueobjects.Weight;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityTaxConfiguration;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.line.SalesNoteLineHeaderDataMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.line.SalesNoteLineTraceabilityMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.tax.SalesNoteTaxConfigurationMapper;
import com.digalco.erp.shared.domain.valueobjects.address.Address;
import com.digalco.erp.shared.domain.valueobjects.fiscal.Exercise;
import com.digalco.erp.shared.domain.valueobjects.fiscal.IntrastatCode;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.name.TradeName;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.payment.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import com.digalco.erp.shared.domain.valueobjects.shipping.ShippingServiceName;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import com.digalco.erp.shared.domain.valueobjects.tax.VatRegime;
import com.digalco.erp.shared.domain.valueobjects.temporal.Date;
import com.digalco.erp.shared.domain.valueobjects.text.ObservationText;
import com.digalco.erp.shared.infrastructure.erp.wingest.commercial.WingestAgentCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("SalesNoteLineEntityMapper (root facade: line albfacli <-> SalesNoteLine)")
class SalesNoteLineEntityMapperTest {

    private static final LocalDate ISSUE_DATE = LocalDate.of(2026, 3, 10);
    private static final LocalDate ORDER_DATE = LocalDate.of(2026, 3, 1);

    private static final int EXERCISE = 2026;

    // Wingest stores the fiscal year in a two digit column, so the persisted exercise is the
    // two digit form of the domain exercise (ADR-037).
    private static final int STORED_EXERCISE = 26;
    private static final int NOTE_NUMBER = 100;
    private static final int CUSTOMER_CODE = 42;
    private static final int LINE_NUMBER = 1;

    // The line identifier reserved by the counter service and written into IDLINEA.
    private static final int LINE_ID = 42;

    private static final String CHANNEL = "B";
    private static final String USER_CODE = "TML";
    private static final String CUSTOMER_ORDER_REFERENCE = "CUSTOMER-ORDER-9";

    // ====================================================================
    // toEntity: the identification group
    // ====================================================================

    @Nested
    @DisplayName("toEntity: the identification group")
    class ToEntityIdentification {

        @Test
        @DisplayName("CAN writes the fixed channel 'B'")
        void to_entity_writes_the_fixed_channel() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNote(), LINE_ID);

            assertThat(entity.getIdentification().getCan()).isEqualTo(CHANNEL);
        }

        @Test
        @DisplayName("EJEALB and NUMALB write the natural key of the header")
        void to_entity_writes_the_natural_key_of_the_header() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNote(), LINE_ID);

            assertThat(entity.getIdentification().getEjealb()).isEqualTo(STORED_EXERCISE);
            assertThat(entity.getIdentification().getNumalb()).isEqualTo(NOTE_NUMBER);
        }

        @Test
        @DisplayName("NUMLIN writes the line number of the line")
        void to_entity_writes_the_line_number() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNote(), LINE_ID);

            assertThat(entity.getIdentification().getNumlin()).isEqualTo(LINE_NUMBER);
        }

        @Test
        @DisplayName("IDLINEA writes the line identifier the caller reserved")
        void to_entity_writes_the_reserved_line_identifier() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNote(), LINE_ID);

            assertThat(entity.getIdentification().getIdlinea()).isEqualTo(LINE_ID);
        }
    }

    // ====================================================================
    // toEntity: the header data group
    // ====================================================================

    @Nested
    @DisplayName("toEntity: the header data group")
    class ToEntityHeaderData {

        @Test
        @DisplayName("CODCLI writes the customer code of the header")
        void to_entity_writes_the_customer_code() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNote(), LINE_ID);

            assertThat(entity.getHeaderData().getCodcli()).isEqualTo(CUSTOMER_CODE);
        }

        @Test
        @DisplayName("CODUSU writes the fixed user code 'TML'")
        void to_entity_writes_the_user_code() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNote(), LINE_ID);

            assertThat(entity.getHeaderData().getCodusu()).isEqualTo(USER_CODE);
        }

        @Test
        @DisplayName("NUMPEDCLI writes the customer order reference of the header")
        void to_entity_writes_the_customer_order_reference() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNote(), LINE_ID);

            assertThat(entity.getHeaderData().getNumpedcli()).isEqualTo(CUSTOMER_ORDER_REFERENCE);
        }

        @Test
        @DisplayName("NUMPEDCLI truncates the customer order reference to 30 characters")
        void to_entity_truncates_the_customer_order_reference() {
            SalesNote note = aEuroNote("CUSTOMER-ORDER-0123456789ABCDEFGHIJ");
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), note, LINE_ID);

            assertThat(entity.getHeaderData().getNumpedcli())
                    .hasSize(30)
                    .isEqualTo("CUSTOMER-ORDER-0123456789ABCDE");
        }

        @Test
        @DisplayName("CODREP writes the NONE code 4 when the note carries no commercial agent")
        void to_entity_writes_the_none_code_without_a_commercial_agent() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNote(), LINE_ID);

            assertThat(entity.getHeaderData().getCodrep())
                    .isEqualTo(WingestAgentCode.NONE.code());
        }

        @Test
        @DisplayName("CODREP mirrors the code of the agent of the note")
        void to_entity_mirrors_the_code_of_the_agent_of_the_note() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNoteWithAgent("DIGALCO"), LINE_ID);

            assertThat(entity.getHeaderData().getCodrep()).isEqualTo(102);
        }
    }

    // ====================================================================
    // toEntity: the item group
    // ====================================================================

    @Nested
    @DisplayName("toEntity: the item group")
    class ToEntityItem {

        @Test
        @DisplayName("CODART writes the SKU of the line")
        void to_entity_writes_the_sku() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNote(), LINE_ID);

            assertThat(entity.getItem().getCodart()).isEqualTo("SKU-1");
        }

        @Test
        @DisplayName("DESMOD writes the description of the line")
        void to_entity_writes_the_description() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNote(), LINE_ID);

            assertThat(entity.getItem().getDesmod()).isEqualTo("Description 1");
        }

        @Test
        @DisplayName("DESMOD truncates the description to 50 characters")
        void to_entity_truncates_the_description() {
            SalesNoteLine line = aLine("Description 1 with a very long text that does not fit");
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(line, aEuroNote(), LINE_ID);

            assertThat(entity.getItem().getDesmod()).hasSize(50);
        }

        @Test
        @DisplayName("COMENTAR does not write the customs heading")
        void to_entity_does_not_write_the_customs_heading() {
            SalesNoteLine line = aLineWithIntrastatCode();
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(line, aEuroNote(), LINE_ID);

            assertThat(entity.getItem().getComentar()).doesNotContain("847130");
        }

        @Test
        @DisplayName("COMENTAR writes an empty text when the line has no intrastat code")
        void to_entity_writes_an_empty_comment_without_intrastat_code() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNote(), LINE_ID);

            assertThat(entity.getItem().getComentar()).isEmpty();
        }

        @Test
        @DisplayName("CANPED and CANSER write the quantity of the line")
        void to_entity_writes_the_quantity() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNote(), LINE_ID);

            assertThat(entity.getItem().getCanped()).isEqualByComparingTo("2.000");
            assertThat(entity.getItem().getCanser()).isEqualByComparingTo("2.000");
        }

        @Test
        @DisplayName("CODALM writes an empty warehouse code — the domain does not transport one")
        void to_entity_writes_an_empty_warehouse_code() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNote(), LINE_ID);

            assertThat(entity.getItem().getCodalm()).isEmpty();
        }
    }

    // ====================================================================
    // toEntity: the pricing group
    // ====================================================================

    @Nested
    @DisplayName("toEntity: the pricing group")
    class ToEntityPricing {

        @Test
        @DisplayName("PREVEN and PRECOS write the unit price and the unit cost")
        void to_entity_writes_the_unit_price_and_the_unit_cost() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNote(), LINE_ID);

            assertThat(entity.getPricing().getPreven()).isEqualByComparingTo("100.000000");
            assertThat(entity.getPricing().getPrecos()).isEqualByComparingTo("60.000000");
        }

        @Test
        @DisplayName("TANDTO writes the percentage of the discount of the line")
        void to_entity_writes_the_discount_percentage() {
            SalesNote note = aEuroNoteWithDiscount();
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLineWithDiscount(), note, LINE_ID);

            assertThat(entity.getPricing().getTandto()).isEqualByComparingTo("10.00");
        }

        @Test
        @DisplayName("TANDTO writes zero when the line has no discount")
        void to_entity_writes_zero_discount_without_discount() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNote(), LINE_ID);

            assertThat(entity.getPricing().getTandto()).isEqualByComparingTo("0.00");
        }

        @Test
        @DisplayName("SUBTOT and NETO write the total of the line")
        void to_entity_writes_the_line_total() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNote(), LINE_ID);

            assertThat(entity.getPricing().getSubtot()).isEqualByComparingTo("200.000000");
            assertThat(entity.getPricing().getNeto()).isEqualByComparingTo("200.000000");
        }

        @Test
        @DisplayName("a USD note writes the line amounts in the base currency")
        void to_entity_writes_the_line_amounts_in_the_base_currency() {
            SalesNote note = aUsdNote();
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aUsdLine(), note, LINE_ID);

            assertThat(entity.getPricing().getPreven()).isEqualByComparingTo("100.000000");
            assertThat(entity.getPricing().getPrecos()).isEqualByComparingTo("60.000000");
            assertThat(entity.getPricing().getSubtot()).isEqualByComparingTo("100.000000");
            assertThat(entity.getPricing().getNeto()).isEqualByComparingTo("100.000000");
        }

        @Test
        @DisplayName("a EUR note writes the document amounts in the non-div columns and writes zero in the div columns")
        void to_entity_writes_the_document_amounts_for_a_euro_note() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNote(), LINE_ID);

            assertThat(entity.getPricing().getPreven()).isEqualByComparingTo("100.000000");
            assertThat(entity.getPricing().getPrecos()).isEqualByComparingTo("60.000000");
            assertThat(entity.getPricing().getSubtot()).isEqualByComparingTo("200.000000");
            assertThat(entity.getPricing().getNeto()).isEqualByComparingTo("200.000000");
            assertThat(entity.getTraceability().getPrediv()).isEqualByComparingTo("0.000000");
            assertThat(entity.getTraceability().getSubtotdiv()).isEqualByComparingTo("0.000000");
        }

        @Test
        @DisplayName("TIPIVAART writes the code of the VAT category of the line")
        void to_entity_writes_the_vat_category_code() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNote(), LINE_ID);

            assertThat(entity.getPricing().getTipivaart()).isEqualTo("N");
        }
    }

    // ====================================================================
    // toEntity: the logistics group
    // ====================================================================

    @Nested
    @DisplayName("toEntity: the logistics group")
    class ToEntityLogistics {

        @Test
        @DisplayName("FECENT and FECCAD widen the issue date of the header to the start of the day")
        void to_entity_writes_the_issue_date_at_start_of_day() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNote(), LINE_ID);

            assertThat(entity.getLogistics().getFecent()).isEqualTo(ISSUE_DATE.atStartOfDay());
            assertThat(entity.getLogistics().getFeccad()).isEqualTo(ISSUE_DATE.atStartOfDay());
        }

        @Test
        @DisplayName("FECGAR writes the issue date plus the warranty days")
        void to_entity_writes_the_warranty_date() {
            SalesNoteLine line = aLineWithWarranty();
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(line, aEuroNote(), LINE_ID);

            assertThat(entity.getLogistics().getFecgar())
                    .isEqualTo(ISSUE_DATE.plusDays(30).atStartOfDay());
        }

        @Test
        @DisplayName("UBICA writes the fixed flag '0' — the domain does not transport a location")
        void to_entity_writes_the_fixed_location_flag() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNote(), LINE_ID);

            assertThat(entity.getLogistics().getUbica()).isEqualTo("0");
        }

        @Test
        @DisplayName("PESO writes the weight of the line")
        void to_entity_writes_the_weight() {
            SalesNoteLine line = aLineWithWeight(new BigDecimal("3.250"));
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(line, aEuroNote(), LINE_ID);

            assertThat(entity.getLogistics().getPeso()).isEqualByComparingTo("3.250000");
        }
    }

    // ====================================================================
    // toEntity: the traceability group
    // ====================================================================

    @Nested
    @DisplayName("toEntity: the traceability group")
    class ToEntityTraceability {

        @Test
        @DisplayName("SERIE writes the serial numbers separated by a comma")
        void to_entity_writes_the_serial_numbers() {
            SalesNoteLine line = aLineWithSerialNumbers();
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(line, aEuroNote(), LINE_ID);

            assertThat(entity.getTraceability().getSerie()).isEqualTo("SN-A,SN-B");
        }

        @Test
        @DisplayName("SERIE writes a single serial number alone, without a separator")
        void to_entity_writes_a_single_serial_number_without_separator() {
            SalesNoteLine line = aLineWithASingleSerialNumber();
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(line, aEuroNote(), LINE_ID);

            assertThat(entity.getTraceability().getSerie()).isEqualTo("SN-A");
        }

        @Test
        @DisplayName("SERIE writes an empty text when the line has no serial numbers")
        void to_entity_writes_an_empty_serie_without_serial_numbers() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNote(), LINE_ID);

            assertThat(entity.getTraceability().getSerie()).isEmpty();
        }

        @Test
        @DisplayName("a EUR note writes zero in the three *div amounts — the DDL forbids null")
        void to_entity_writes_zero_in_the_div_amounts_for_a_euro_note() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNote(), LINE_ID);

            assertThat(entity.getTraceability().getPrediv()).isEqualByComparingTo("0.000000");
            assertThat(entity.getTraceability().getSubtotdiv()).isEqualByComparingTo("0.000000");
            assertThat(entity.getTraceability().getPunverdiv()).isEqualByComparingTo("0.000000");
        }

        @Test
        @DisplayName("a line that had a foreign currency is written back with the three *div amounts cleared")
        void to_entity_clears_the_div_amounts_when_the_note_has_no_foreign_currency() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aUsdLine(), aUsdNote(), LINE_ID);
            assertThat(entity.getTraceability().getPrediv()).isEqualByComparingTo("125.000000");

            SalesNoteLineTraceabilityMapper.toEntity(entity, aLine(), aEuroNote());

            assertThat(entity.getTraceability().getPrediv()).isEqualByComparingTo("0.000000");
            assertThat(entity.getTraceability().getSubtotdiv()).isEqualByComparingTo("0.000000");
            assertThat(entity.getTraceability().getPunverdiv()).isEqualByComparingTo("0.000000");
        }

        @Test
        @DisplayName("a USD note writes the document amounts in the three *div amounts")
        void to_entity_writes_the_document_amounts_in_the_div_amounts() {
            SalesNote note = aUsdNote();
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aUsdLine(), note, LINE_ID);

            assertThat(entity.getTraceability().getPrediv()).isEqualByComparingTo("125.000000");
            assertThat(entity.getTraceability().getSubtotdiv()).isEqualByComparingTo("125.000000");
            assertThat(entity.getTraceability().getPunverdiv()).isEqualByComparingTo("0.000000");
        }

        @Test
        @DisplayName("the document amount of the line is the base amount times the exchange rate")
        void to_entity_writes_the_document_amount_as_the_base_amount_times_the_rate() {
            SalesNote note = aUsdNote();
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aUsdLine(), note, LINE_ID);

            assertThat(entity.getPricing().getPreven().multiply(new BigDecimal("1.25")))
                    .isEqualByComparingTo(entity.getTraceability().getPrediv());
            assertThat(entity.getPricing().getSubtot().multiply(new BigDecimal("1.25")))
                    .isEqualByComparingTo(entity.getTraceability().getSubtotdiv());
        }

        @Test
        @DisplayName("PUNVERDIV writes zero — the exchange rate travels in the header, not in the line")
        void to_entity_writes_zero_punverdiv() {
            SalesNote note = aUsdNote();
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aUsdLine(), note, LINE_ID);

            assertThat(entity.getTraceability().getPunverdiv()).isEqualByComparingTo("0.000000");
        }
    }

    // ====================================================================
    // toDomain: the commercial agent of the line
    // ====================================================================

    @Nested
    @DisplayName("toDomain: the commercial agent of the line")
    class ToDomainCommercialAgent {

        @Test
        @DisplayName("toDomainCommercialAgent returns the agent name of the line code")
        void to_domain_commercial_agent_returns_the_agent_of_the_line_code() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNoteWithAgent("DIGALCO"), LINE_ID);

            assertThat(SalesNoteLineHeaderDataMapper.toDomainCommercialAgent(entity))
                    .contains(AgentName.create("DIGALCO"));
        }

        @Test
        @DisplayName("toDomainCommercialAgent is empty for the NONE code")
        void to_domain_commercial_agent_is_empty_for_the_none_code() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNote(), LINE_ID);

            assertThat(SalesNoteLineHeaderDataMapper.toDomainCommercialAgent(entity)).isEmpty();
        }
    }

    // ====================================================================
    // toDomain: the line rehydrated from the entity
    // ====================================================================

    @Nested
    @DisplayName("toDomain: the line rehydrated from the entity")
    class ToDomain {

        @Test
        @DisplayName("a null entity rehydrates to null")
        void to_domain_of_a_null_entity_is_null() {
            assertThat(SalesNoteLineEntityMapper.toDomain(null)).isNull();
        }

        @Test
        @DisplayName("the line number is rehydrated")
        void to_domain_rehydrates_the_line_number() {
            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(aMappedLine());

            assertThat(line.lineNumber().value()).isEqualTo(LINE_NUMBER);
        }

        @Test
        @DisplayName("a standalone line is rehydrated as a standalone line")
        void to_domain_rehydrates_the_role_as_standalone() {
            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(aMappedLine());

            assertThat(line.role()).isEqualTo(LineRole.STANDALONE);
            assertThat(line.parentLineNumber()).isEmpty();
            assertThat(line.isMainComponent()).isFalse();
        }

        @Test
        @DisplayName("the SKU and the description are rehydrated")
        void to_domain_rehydrates_the_sku_and_the_description() {
            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(aMappedLine());

            assertThat(line.sku().value()).isEqualTo("SKU-1");
            assertThat(line.description().value()).isEqualTo("Description 1");
        }

        @Test
        @DisplayName("the weight and the quantity are rehydrated")
        void to_domain_rehydrates_the_weight_and_the_quantity() {
            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(aMappedLine());

            assertThat(line.weight().kilograms()).isEqualByComparingTo("1.000");
            assertThat(line.quantity().value()).isEqualByComparingTo("2.000");
        }

        @Test
        @DisplayName("the warranty days are rehydrated from the difference between FECGAR and FECENT")
        void to_domain_rehydrates_the_warranty_days() {
            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(aMappedLineWithWarranty());

            assertThat(line.warranty().days()).isEqualTo(30);
            assertThat(line.warranty().type()).isEqualTo(WarrantyType.STANDARD);
        }

        @Test
        @DisplayName("a line without warranty rehydrates a coverage without days")
        void to_domain_rehydrates_a_line_without_warranty() {
            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(aMappedLine());

            assertThat(line.warranty().days()).isZero();
            assertThat(line.warranty().type()).isEqualTo(WarrantyType.NONE);
        }

        @Test
        @DisplayName("the pricing is rehydrated with the unit price, the unit cost and the line total")
        void to_domain_rehydrates_the_pricing() {
            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(aMappedLine());

            assertThat(line.pricing().unitPrice().value()).isEqualByComparingTo("100.00");
            assertThat(line.pricing().unitCost().value()).isEqualByComparingTo("60.00");
            assertThat(line.pricing().lineTotal().value()).isEqualByComparingTo("200.00");
            assertThat(line.pricing().unitPrice().currency()).isEqualTo(Currency.EUR);
        }

        @Test
        @DisplayName("the discount of the line is rehydrated from TANDTO")
        void to_domain_rehydrates_the_discount() {
            SalesNote note = aEuroNoteWithDiscount();
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLineWithDiscount(), note, LINE_ID);
            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity);

            assertThat(line.pricing().discount().kind())
                    .isEqualTo(LineDiscount.LineDiscountKind.PERCENTAGE_CASCADE);
            assertThat(line.pricing().discount().percentageSteps())
                    .containsExactly(new BigDecimal("10.00"));
        }

        @Test
        @DisplayName("the VAT information is rehydrated from the code of the category")
        void to_domain_rehydrates_the_vat_information() {
            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(aMappedLine());

            assertThat(line.taxInfo().vatType()).isEqualTo(ProductVatType.STANDARD);
        }

        @Test
        @DisplayName("the VAT rate of the line is rehydrated from the TPCIVA of the header tramo")
        void to_domain_rehydrates_the_vat_rate_from_the_header_tramo() {
            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(aMappedLine(), Currency.EUR,
                    BigDecimal.ONE, aHeaderTaxConfiguration());

            assertThat(line.taxInfo().vatType()).isEqualTo(ProductVatType.STANDARD);
            assertThat(line.taxInfo().vatRate().value()).isEqualByComparingTo("21.00");
        }

        @Test
        @DisplayName("the serial numbers are rehydrated from the comma separated text")
        void to_domain_rehydrates_the_serial_numbers() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLineWithSerialNumbers(),
                    aEuroNote(), LINE_ID);
            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity);

            assertThat(line.serialNumbers()).hasSize(2);
            assertThat(line.serialNumbers().get(0).value()).isEqualTo("SN-A");
            assertThat(line.serialNumbers().get(1).value()).isEqualTo("SN-B");
        }

        @Test
        @DisplayName("a legacy row written with the semicolon separator still rehydrates its serial numbers")
        void to_domain_rehydrates_the_serial_numbers_of_a_legacy_semicolon_row() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLineWithSerialNumbers(),
                    aEuroNote(), LINE_ID);
            entity.getTraceability().setSerie("SN-A;SN-B");
            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity);

            assertThat(line.serialNumbers()).hasSize(2);
            assertThat(line.serialNumbers().get(0).value()).isEqualTo("SN-A");
            assertThat(line.serialNumbers().get(1).value()).isEqualTo("SN-B");
        }

        @Test
        @DisplayName("a line without serial numbers rehydrates an empty list")
        void to_domain_rehydrates_an_empty_list_without_serial_numbers() {
            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(aMappedLine());

            assertThat(line.serialNumbers()).isEmpty();
        }

        @Test
        @DisplayName("the rehydrated line carries no customs heading")
        void to_domain_rehydrates_no_customs_heading() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLineWithIntrastatCode(),
                    aEuroNote(), LINE_ID);
            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity);

            assertThat(line.intrastatCode()).isEmpty();
        }

        @Test
        @DisplayName("a USD line rehydrates its amounts in the document currency")
        void to_domain_rehydrates_the_amounts_in_the_document_currency() {
            SalesNote note = aUsdNote();
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aUsdLine(), note, LINE_ID);
            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity, Currency.USD,
                    new BigDecimal("1.25"));

            assertThat(line.pricing().unitPrice().currency()).isEqualTo(Currency.USD);
            assertThat(line.pricing().unitPrice().value()).isEqualByComparingTo("125.00");
            assertThat(line.pricing().lineTotal().value()).isEqualByComparingTo("125.00");
        }

        @Test
        @DisplayName("a USD line rehydrates its unit cost in the document currency")
        void to_domain_rehydrates_the_unit_cost_in_the_document_currency() {
            SalesNote note = aUsdNote();
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aUsdLine(), note, LINE_ID);
            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity, Currency.USD,
                    new BigDecimal("1.25"));

            assertThat(line.pricing().unitCost().currency()).isEqualTo(Currency.USD);
            assertThat(line.pricing().unitCost().value()).isEqualByComparingTo("75.00");
        }
    }

    // ====================================================================
    // the real commercial figures of the line
    // ====================================================================

    @Nested
    @DisplayName("the real prices and costs of the line")
    class RealCommercialFigures {

        @Test
        @DisplayName("a line with a real price, a real cost and a percentage discount stores the real amounts")
        void a_line_with_a_percentage_discount_stores_the_real_amounts() {
            SalesNote note = aEuroNoteWithDiscount();
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLineWithDiscount(), note, LINE_ID);

            assertThat(entity.getPricing().getPreven()).isEqualByComparingTo("100.000000");
            assertThat(entity.getPricing().getPrecos()).isEqualByComparingTo("60.000000");
            assertThat(entity.getPricing().getSubtot()).isEqualByComparingTo("180.000000");
            assertThat(entity.getPricing().getNeto()).isEqualByComparingTo("180.000000");
            assertThat(entity.getPricing().getTandto()).isEqualByComparingTo("10.00");

            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity);

            assertThat(line.pricing().unitPrice().value()).isEqualByComparingTo("100.00");
            assertThat(line.pricing().unitCost().value()).isEqualByComparingTo("60.00");
            assertThat(line.pricing().lineTotal().value()).isEqualByComparingTo("180.00");
            assertThat(line.pricing().discount().kind())
                    .isEqualTo(LineDiscount.LineDiscountKind.PERCENTAGE_CASCADE);
            assertThat(line.pricing().discount().percentageSteps())
                    .containsExactly(new BigDecimal("10.00"));
        }

        @Test
        @DisplayName("a gift article at price zero stores zero amounts")
        void a_gift_article_stores_zero_amounts() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aGiftLine(), aEuroNote(), LINE_ID);

            assertThat(entity.getPricing().getPreven()).isEqualByComparingTo("0.000000");
            assertThat(entity.getPricing().getSubtot()).isEqualByComparingTo("0.000000");
            assertThat(entity.getPricing().getNeto()).isEqualByComparingTo("0.000000");

            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity);

            assertThat(line.pricing().lineTotal().value()).isEqualByComparingTo("0.00");
        }

        @Test
        @DisplayName("a fixed amount discount stores the real line total and no percentage")
        void a_fixed_amount_discount_stores_the_real_line_total() {
            SalesNoteLineEntity entity = SalesNoteLineEntityMapper.toEntity(aLineWithFixedDiscount(),
                    aEuroNote(), LINE_ID);

            assertThat(entity.getPricing().getSubtot()).isEqualByComparingTo("187.500000");
            assertThat(entity.getPricing().getNeto()).isEqualByComparingTo("187.500000");
            // A fixed amount has no percentage, and the bridge does not invent one.
            assertThat(entity.getPricing().getTandto()).isEqualByComparingTo("0.00");

            SalesNoteLine line = SalesNoteLineEntityMapper.toDomain(entity);

            // Known fidelity limit: the discount kind is not round-trippable, but the real amount is.
            assertThat(line.pricing().lineTotal().value()).isEqualByComparingTo("187.50");
        }
    }

    // ====================================================================
    // Fixtures
    // ====================================================================

    private static SalesNoteLineEntity aMappedLine() {
        return SalesNoteLineEntityMapper.toEntity(aLine(), aEuroNote(), LINE_ID);
    }

    private static SalesNoteLineEntity aMappedLineWithWarranty() {
        return SalesNoteLineEntityMapper.toEntity(aLineWithWarranty(), aEuroNote(), LINE_ID);
    }

    // The header holds the VAT rates of the document: the line only carries the category, so the
    // tramo of the category is the one that resolves the rate.
    private static TaxConfiguration aHeaderTaxConfiguration() {
        SalesNoteEntityTaxConfiguration configuration = new SalesNoteEntityTaxConfiguration();
        configuration.setRegiva("RE");
        configuration.setTpciva1(new BigDecimal("21.000"));
        return SalesNoteTaxConfigurationMapper.toDomain(configuration, null);
    }

    private static SalesNoteLine aLine() {
        return aLine("Description 1");
    }

    private static SalesNoteLine aLine(String description) {
        return aLine(description, null);
    }

    private static SalesNoteLine aLineWithIntrastatCode() {
        return aLine("Description 1", IntrastatCode.create("8471.30"));
    }

    private static SalesNoteLine aLine(String description, IntrastatCode intrastatCode) {
        return new SalesNoteLine(
                LineHierarchy.standalone(LineNumber.create(LINE_NUMBER)),
                ProductSku.create("SKU-1"),
                LineDescription.create(description),
                Weight.create(new BigDecimal("1.000")),
                Optional.ofNullable(intrastatCode),
                Quantity.create(new BigDecimal("2")),
                WarrantyCoverage.none(),
                LineCommercialPricing.create(amount("60.00", Currency.EUR), amount("100.00", Currency.EUR),
                        LineDiscount.none(), Quantity.create(new BigDecimal("2"))),
                LineTaxInfo.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00"))),
                List.of(),
                List.of());
    }

    private static SalesNoteLine aLineWithDiscount() {
        return aLineWithDiscount("Description 1");
    }

    private static SalesNoteLine aLineWithDiscount(String description) {
        return new SalesNoteLine(
                LineHierarchy.standalone(LineNumber.create(LINE_NUMBER)),
                ProductSku.create("SKU-1"),
                LineDescription.create(description),
                Weight.create(new BigDecimal("1.000")),
                Optional.empty(),
                Quantity.create(new BigDecimal("2")),
                WarrantyCoverage.none(),
                LineCommercialPricing.create(amount("60.00", Currency.EUR), amount("100.00", Currency.EUR),
                        LineDiscount.percentageCascade(List.of(new BigDecimal("10.00"))),
                        Quantity.create(new BigDecimal("2"))),
                LineTaxInfo.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00"))),
                List.of(),
                List.of());
    }

    private static SalesNoteLine aGiftLine() {
        return new SalesNoteLine(
                LineHierarchy.standalone(LineNumber.create(LINE_NUMBER)),
                ProductSku.create("SKU-1"),
                LineDescription.create("Description 1"),
                Weight.create(new BigDecimal("1.000")),
                Optional.empty(),
                Quantity.create(new BigDecimal("1")),
                WarrantyCoverage.none(),
                LineCommercialPricing.create(amount("0.00", Currency.EUR), amount("0.00", Currency.EUR),
                        LineDiscount.none(), Quantity.create(new BigDecimal("1"))),
                LineTaxInfo.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00"))),
                List.of(),
                List.of());
    }

    private static SalesNoteLine aLineWithFixedDiscount() {
        return new SalesNoteLine(
                LineHierarchy.standalone(LineNumber.create(LINE_NUMBER)),
                ProductSku.create("SKU-1"),
                LineDescription.create("Description 1"),
                Weight.create(new BigDecimal("1.000")),
                Optional.empty(),
                Quantity.create(new BigDecimal("2")),
                WarrantyCoverage.none(),
                LineCommercialPricing.create(amount("60.00", Currency.EUR), amount("100.00", Currency.EUR),
                        LineDiscount.fixedAmount(amount("12.50", Currency.EUR)),
                        Quantity.create(new BigDecimal("2"))),
                LineTaxInfo.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00"))),
                List.of(),
                List.of());
    }

    private static SalesNoteLine aLineWithWarranty() {
        return new SalesNoteLine(
                LineHierarchy.standalone(LineNumber.create(LINE_NUMBER)),
                ProductSku.create("SKU-1"),
                LineDescription.create("Description 1"),
                Weight.create(new BigDecimal("1.000")),
                Optional.empty(),
                Quantity.create(new BigDecimal("2")),
                WarrantyCoverage.standard(30),
                LineCommercialPricing.create(amount("60.00", Currency.EUR), amount("100.00", Currency.EUR),
                        LineDiscount.none(), Quantity.create(new BigDecimal("2"))),
                LineTaxInfo.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00"))),
                List.of(),
                List.of());
    }

    private static SalesNoteLine aLineWithWeight(BigDecimal weight) {
        return new SalesNoteLine(
                LineHierarchy.standalone(LineNumber.create(LINE_NUMBER)),
                ProductSku.create("SKU-1"),
                LineDescription.create("Description 1"),
                Weight.create(weight),
                Optional.empty(),
                Quantity.create(new BigDecimal("2")),
                WarrantyCoverage.none(),
                LineCommercialPricing.create(amount("60.00", Currency.EUR), amount("100.00", Currency.EUR),
                        LineDiscount.none(), Quantity.create(new BigDecimal("2"))),
                LineTaxInfo.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00"))),
                List.of(),
                List.of());
    }

    private static SalesNoteLine aLineWithSerialNumbers() {
        return new SalesNoteLine(
                LineHierarchy.standalone(LineNumber.create(LINE_NUMBER)),
                ProductSku.create("SKU-1"),
                LineDescription.create("Description 1"),
                Weight.create(new BigDecimal("1.000")),
                Optional.empty(),
                Quantity.create(new BigDecimal("2")),
                WarrantyCoverage.none(),
                LineCommercialPricing.create(amount("60.00", Currency.EUR), amount("100.00", Currency.EUR),
                        LineDiscount.none(), Quantity.create(new BigDecimal("2"))),
                LineTaxInfo.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00"))),
                List.of(SerialNumber.create("SN-A"), SerialNumber.create("SN-B")),
                List.of());
    }

    private static SalesNoteLine aLineWithASingleSerialNumber() {
        return new SalesNoteLine(
                LineHierarchy.standalone(LineNumber.create(LINE_NUMBER)),
                ProductSku.create("SKU-1"),
                LineDescription.create("Description 1"),
                Weight.create(new BigDecimal("1.000")),
                Optional.empty(),
                Quantity.create(new BigDecimal("1")),
                WarrantyCoverage.none(),
                LineCommercialPricing.create(amount("60.00", Currency.EUR), amount("100.00", Currency.EUR),
                        LineDiscount.none(), Quantity.create(new BigDecimal("1"))),
                LineTaxInfo.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00"))),
                List.of(SerialNumber.create("SN-A")),
                List.of());
    }

    private static SalesNoteLine aUsdLine() {
        return new SalesNoteLine(
                LineHierarchy.standalone(LineNumber.create(LINE_NUMBER)),
                ProductSku.create("SKU-1"),
                LineDescription.create("Description 1"),
                Weight.create(new BigDecimal("1.000")),
                Optional.empty(),
                Quantity.create(new BigDecimal("1")),
                WarrantyCoverage.none(),
                LineCommercialPricing.create(amount("75.00", Currency.USD), amount("125.00", Currency.USD),
                        LineDiscount.none(), Quantity.create(new BigDecimal("1"))),
                LineTaxInfo.create(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00"))),
                List.of(),
                List.of());
    }

    private static SalesNote aEuroNote() {
        return aEuroNote(CUSTOMER_ORDER_REFERENCE);
    }

    private static SalesNote aEuroNote(String customerOrderReference) {
        Currency currency = Currency.EUR;
        DocumentTotals totals = DocumentTotals.create(amount("200.00", currency), amount("42.00", currency),
                amount("0.00", currency), amount("242.00", currency),
                List.of(new VatBreakdownLine(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")),
                        amount("200.00", currency), amount("42.00", currency), amount("242.00", currency))));
        return assembleNote(currency, BigDecimal.ONE, List.of(aLine()), totals, customerOrderReference);
    }

    private static SalesNote aEuroNoteWithAgent(String agentName) {
        Currency currency = Currency.EUR;
        DocumentTotals totals = DocumentTotals.create(amount("200.00", currency), amount("42.00", currency),
                amount("0.00", currency), amount("242.00", currency),
                List.of(new VatBreakdownLine(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")),
                        amount("200.00", currency), amount("42.00", currency), amount("242.00", currency))));
        return assembleNote(currency, BigDecimal.ONE, List.of(aLine()), totals,
                CUSTOMER_ORDER_REFERENCE, AgentName.create(agentName));
    }

    private static SalesNote aEuroNoteWithDiscount() {
        Currency currency = Currency.EUR;
        DocumentTotals totals = DocumentTotals.create(amount("180.00", currency), amount("37.80", currency),
                amount("0.00", currency), amount("217.80", currency),
                List.of(new VatBreakdownLine(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")),
                        amount("180.00", currency), amount("37.80", currency), amount("217.80", currency))));
        return assembleNote(currency, BigDecimal.ONE, List.of(aLineWithDiscount()), totals,
                CUSTOMER_ORDER_REFERENCE);
    }

    private static SalesNote aUsdNote() {
        Currency currency = Currency.USD;
        DocumentTotals totals = DocumentTotals.create(amount("125.00", currency), amount("26.25", currency),
                amount("0.00", currency), amount("151.25", currency),
                List.of(new VatBreakdownLine(ProductVatType.STANDARD, VatRate.create(new BigDecimal("21.00")),
                        amount("125.00", currency), amount("26.25", currency), amount("151.25", currency))));
        return assembleNote(currency, new BigDecimal("1.25"), List.of(aUsdLine()), totals,
                CUSTOMER_ORDER_REFERENCE);
    }

    private static SalesNote assembleNote(Currency currency,
                                          BigDecimal exchangeRate,
                                          List<SalesNoteLine> lines,
                                          DocumentTotals totals,
                                          String customerOrderReference) {
        return assembleNote(currency, exchangeRate, lines, totals, customerOrderReference, null);
    }

    private static SalesNote assembleNote(Currency currency,
                                          BigDecimal exchangeRate,
                                          List<SalesNoteLine> lines,
                                          DocumentTotals totals,
                                          String customerOrderReference,
                                          AgentName commercialAgent) {
        return SalesNote.create(
                Exercise.create(EXERCISE),
                BillingSeries.MAIN,
                NoteNumber.create(NOTE_NUMBER),
                DocumentDates.create(Date.of(ISSUE_DATE), Date.of(ISSUE_DATE), Date.of(ORDER_DATE)),
                References.create(
                        NoteReference.create("ORDER-1"),
                        NoteReference.create(customerOrderReference),
                        NoteReference.create("12345")),
                SalesCustomer.create(Code.create(CUSTOMER_CODE), TradeName.create("ACME")),
                commercialAgent,
                PaymentMethod.create(PaymentMethodName.create("Transfer"),
                        PaymentDays.of(List.of(10, 20)), PaymentIntervalDays.create(30),
                        NumberOfPayments.create(2)),
                BillingType.MONTHLY,
                TaxConfiguration.create(VatRegime.of("RE"), VatExemption.NONE,
                        DocumentVatRates.create(Map.of(ProductVatType.STANDARD,
                                VatRate.create(new BigDecimal("21.00")))), null),
                totals,
                ShippingDetails.create(
                        TransportType.PAID,
                        Address.create("CALLE", "Principal", "1", null, null, "A Coruña", "15010", "A Coruña",
                                "ES", "España"),
                        Carrier.create(Code.create(7), ShippingServiceName.create("SEUR")),
                        PackageCount.create(2),
                        Weight.create(new BigDecimal("2.500")),
                        Tracking.create("TRK-123", "https://tracking.example.com/1"),
                        null),
                DocumentObservations.create(ObservationText.create("public observation"),
                        ObservationText.create("internal observation")),
                DocumentCurrency.create(currency, exchangeRate),
                lines);
    }

    private static Amount amount(String value, Currency currency) {
        return Amount.create(new BigDecimal(value), currency);
    }
}
