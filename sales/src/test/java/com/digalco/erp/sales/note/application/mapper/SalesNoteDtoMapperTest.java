package com.digalco.erp.sales.note.application.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.digalco.erp.sales.note.application.dto.SalesNoteAddressDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteBatchAllocationDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteCarrierDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteCurrencyDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteCustomerDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDatesDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLineDiscountDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLineDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLineHierarchyDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLinePricingDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLineTaxInfoDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteObservationsDto;
import com.digalco.erp.sales.note.application.dto.SalesNotePaymentMethodDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteReferencesDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteShippingDetailsDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteTaxConfigurationDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteTotalsDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteTrackingDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteVatBreakdownLineDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteVatRateDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteWarrantyDto;
import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteException;
import com.digalco.erp.sales.note.domain.exception.InvalidSalesNoteValueException;
import com.digalco.erp.shared.domain.valueobjects.billing.BillingSeries;
import com.digalco.erp.sales.note.domain.valueobjects.LineDiscount;
import com.digalco.erp.sales.note.domain.valueobjects.LineRole;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.sales.note.domain.valueobjects.VatExemption;
import com.digalco.erp.shared.application.dto.CountryDto;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.shipping.TransportType;
import com.digalco.erp.shared.domain.valueobjects.tax.InvalidProductVatTypeException;
import com.digalco.erp.shared.domain.valueobjects.tax.ProductVatType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("SalesNoteDtoMapper (DTO to domain translation)")
class SalesNoteDtoMapperTest {

    private final SalesNoteDtoMapper mapper = new SalesNoteDtoMapper();

    @Nested
    @DisplayName("Header")
    class Header {

        @Test
        @DisplayName("maps every header field of a complete note")
        void toDomain_maps_every_header_field() {
            SalesNote note = mapper.toDomain(happyPathDto());

            assertThat(note.id().exercise().value()).isEqualTo(2026);
            assertThat(note.series()).isEqualTo(BillingSeries.MAIN);
            assertThat(note.id().number().value()).isEqualTo(42);
            assertThat(note.dates().issueDate().value()).isEqualTo(LocalDate.of(2026, 1, 15));
            assertThat(note.dates().deliveryDate().value()).isEqualTo(LocalDate.of(2026, 1, 20));
            assertThat(note.dates().orderDate().value()).isEqualTo(LocalDate.of(2026, 1, 10));
            assertThat(note.references().orderReference().value()).isEqualTo("ORD-1001");
            assertThat(note.references().customerOrderReference().value()).isEqualTo("CUST-2001");
            assertThat(note.references().webOrderReference().value()).isEqualTo("WEB-3001");
            assertThat(note.customer().code().value()).isEqualTo(1001);
            assertThat(note.customer().tradeName().value()).isEqualTo("Cliente Uno S.L.");
            assertThat(note.commercialAgent()).isPresent();
            assertThat(note.commercialAgent().orElseThrow().value()).isEqualTo("Agente Comercial");
            assertThat(note.paymentMethod().paymentMethod().value()).isEqualTo("Transferencia Bancaria");
            assertThat(note.paymentMethod().paymentDays().values()).hasSize(2);
            assertThat(note.paymentMethod().intervalDays().value()).isEqualTo(30);
            assertThat(note.paymentMethod().numberOfPayments().value()).isEqualTo(2);
            assertThat(note.billingType()).isEqualTo(BillingType.MONTHLY);
            assertThat(note.taxConfiguration().vatRegime().code()).isEqualTo("R1");
            assertThat(note.taxConfiguration().vatExemption()).isEqualTo(VatExemption.NONE);
            assertThat(note.taxConfiguration().documentVatRates().rates().get(ProductVatType.STANDARD).value())
                    .isEqualByComparingTo("21.00");
            assertThat(note.taxConfiguration().withholding()).isNull();
            assertThat(note.totals().taxableBase().value()).isEqualByComparingTo("40.00");
            assertThat(note.totals().taxAmount().value()).isEqualByComparingTo("8.40");
            assertThat(note.totals().withholdingAmount().value()).isEqualByComparingTo("0.00");
            assertThat(note.totals().total().value()).isEqualByComparingTo("48.40");
            assertThat(note.totals().breakdown()).hasSize(1);
            assertThat(note.totals().breakdown().get(0).taxableBase().value()).isEqualByComparingTo("40.00");
            assertThat(note.shippingDetails().transportType()).isEqualTo(TransportType.PAID);
            assertThat(note.shippingDetails().deliveryAddress().city().value()).isEqualTo("A Coruña");
            assertThat(note.shippingDetails().deliveryAddress().country().code().value()).isEqualTo("ES");
            assertThat(note.shippingDetails().carrier().code().value()).isEqualTo(7);
            assertThat(note.shippingDetails().carrier().name().value()).isEqualTo("Transportista Rápido");
            assertThat(note.shippingDetails().packageCount().value()).isEqualTo(3);
            assertThat(note.shippingDetails().weight().kilograms()).isEqualByComparingTo("12.500");
            assertThat(note.shippingDetails().tracking().code()).isEqualTo("TRK-001");
            assertThat(note.shippingDetails().freightCost()).isNull();
            assertThat(note.observations().publicObservations().value()).isEqualTo("Observación visible");
            assertThat(note.observations().internalObservations().value()).isEqualTo("Observación interna");
            assertThat(note.currency().currency()).isEqualTo(Currency.EUR);
            assertThat(note.currency().exchangeRate().rate()).isEqualByComparingTo(BigDecimal.ONE);
            assertThat(note.lines()).hasSize(1);
        }

        @Test
        @DisplayName("maps a note without the optional blocks")
        void toDomain_maps_a_note_without_optional_blocks() {
            SalesNote note = mapper.toDomain(noteDtoWithoutOptionalBlocks());

            assertThat(note.paymentMethod()).isNull();
            assertThat(note.billingType()).isNull();
            assertThat(note.commercialAgent()).isEmpty();
            assertThat(note.shippingDetails()).isNull();
            assertThat(note.lines()).hasSize(1);
            assertThat(note.references().orderReference()).isNull();
            assertThat(note.references().customerOrderReference()).isNull();
            assertThat(note.references().webOrderReference()).isNull();
            assertThat(note.observations().publicObservations()).isNull();
            assertThat(note.observations().internalObservations()).isNull();
        }

        @Test
        @DisplayName("rejects a note without lines")
        void toDomain_rejects_a_note_without_lines() {
            assertThatThrownBy(() -> mapper.toDomain(noteDtoWithoutLines()))
                    .isInstanceOf(InvalidSalesNoteValueException.class)
                    .hasMessageContaining("must contain at least one line");
        }
    }

    @Nested
    @DisplayName("Lines")
    class Lines {

        @Test
        @DisplayName("maps a standalone line with its pricing and fiscal information")
        void toDomain_maps_a_standalone_line() {
            SalesNote note = mapper.toDomain(happyPathDto());

            SalesNoteLine line = note.lines().get(0);
            assertThat(line.role()).isEqualTo(LineRole.STANDALONE);
            assertThat(line.lineNumber().value()).isEqualTo(1);
            assertThat(line.parentLineNumber()).isEmpty();
            assertThat(line.sku().value()).isEqualTo("SKU-0001");
            assertThat(line.description().value()).isEqualTo("Producto A");
            assertThat(line.weight().kilograms()).isEqualByComparingTo("1.500");
            assertThat(line.intrastatCode()).isPresent();
            assertThat(line.intrastatCode().orElseThrow().value()).isEqualTo("8471");
            assertThat(line.quantity().value()).isEqualByComparingTo("2.000");
            assertThat(line.warranty().type().name()).isEqualTo("STANDARD");
            assertThat(line.warranty().days()).isEqualTo(365);
            assertThat(line.pricing().unitCost().value()).isEqualByComparingTo("10.00");
            assertThat(line.pricing().unitPrice().value()).isEqualByComparingTo("20.00");
            assertThat(line.pricing().lineTotal().value()).isEqualByComparingTo("40.00");
            assertThat(line.pricing().discount().kind().name()).isEqualTo("NONE");
            assertThat(line.taxInfo().vatType()).isEqualTo(ProductVatType.STANDARD);
            assertThat(line.taxInfo().vatRate().value()).isEqualByComparingTo("21.00");
            assertThat(line.serialNumbers()).isEmpty();
            assertThat(line.batches()).isEmpty();
        }
    }

    @Nested
    @DisplayName("PackHierarchy")
    class PackHierarchy {

        @Test
        @DisplayName("maps a pack header and its components")
        void toDomain_maps_a_pack_header_and_its_components() {
            SalesNote note = mapper.toDomain(packDto());

            SalesNoteLine header = note.lines().get(0);
            SalesNoteLine mainComponent = note.lines().get(1);
            SalesNoteLine secondaryComponent = note.lines().get(2);

            assertThat(header.role()).isEqualTo(LineRole.PACK_HEADER);
            assertThat(header.parentLineNumber()).isEmpty();
            assertThat(header.lineTotal().value()).isEqualByComparingTo("0.00");
            assertThat(mainComponent.role()).isEqualTo(LineRole.PACK_COMPONENT);
            assertThat(mainComponent.parentLineNumber()).isPresent();
            assertThat(mainComponent.parentLineNumber().orElseThrow().value()).isEqualTo(1);
            assertThat(mainComponent.isMainComponent()).isTrue();
            assertThat(secondaryComponent.role()).isEqualTo(LineRole.PACK_COMPONENT);
            assertThat(secondaryComponent.parentLineNumber().orElseThrow().value()).isEqualTo(1);
            assertThat(secondaryComponent.isMainComponent()).isFalse();
        }
    }

    @Nested
    @DisplayName("CaseInsensitiveTokens")
    class CaseInsensitiveTokens {

        @Test
        @DisplayName("maps a lowercase line role")
        void toDomain_maps_a_lowercase_line_role() {
            SalesNote note = mapper.toDomain(noteDtoWithRole("standalone"));

            assertThat(note.lines().get(0).role()).isEqualTo(LineRole.STANDALONE);
        }

        @Test
        @DisplayName("maps a mixed case pack header role and its components")
        void toDomain_maps_a_mixed_case_pack_header_role() {
            SalesNote note = mapper.toDomain(packDtoWithRoles("Pack_Header", "pack_component"));

            assertThat(note.lines().get(0).role()).isEqualTo(LineRole.PACK_HEADER);
            assertThat(note.lines().get(1).role()).isEqualTo(LineRole.PACK_COMPONENT);
            assertThat(note.lines().get(2).role()).isEqualTo(LineRole.PACK_COMPONENT);
        }

        @Test
        @DisplayName("maps a lowercase billing type")
        void toDomain_maps_a_lowercase_billing_type() {
            SalesNote note = mapper.toDomain(noteDtoWithBillingType("monthly"));

            assertThat(note.billingType()).isEqualTo(BillingType.MONTHLY);
        }

        @Test
        @DisplayName("maps a lowercase VAT exemption")
        void toDomain_maps_a_lowercase_vat_exemption() {
            SalesNote note = mapper.toDomain(noteDtoWithVatExemption("exempt"));

            assertThat(note.taxConfiguration().vatExemption()).isEqualTo(VatExemption.EXEMPT);
        }

        @Test
        @DisplayName("maps a lowercase warranty type")
        void toDomain_maps_a_lowercase_warranty_type() {
            SalesNote note = mapper.toDomain(noteDtoWithWarrantyType("standard"));

            assertThat(note.lines().get(0).warranty().type().name()).isEqualTo("STANDARD");
        }

        @Test
        @DisplayName("maps a lowercase discount kind")
        void toDomain_maps_a_lowercase_discount_kind() {
            SalesNote note = mapper.toDomain(noteDtoWithDiscountKind("none"));

            assertThat(note.lines().get(0).pricing().discount().kind())
                    .isEqualTo(LineDiscount.LineDiscountKind.NONE);
        }

        @Test
        @DisplayName("maps a lowercase transport type")
        void toDomain_maps_a_lowercase_transport_type() {
            SalesNote note = mapper.toDomain(noteDtoWithTransportType("paid"));

            assertThat(note.shippingDetails().transportType()).isEqualTo(TransportType.PAID);
        }

        @Test
        @DisplayName("maps an enum token padded with whitespace")
        void toDomain_maps_an_enum_token_padded_with_whitespace() {
            SalesNote note = mapper.toDomain(noteDtoWithRole("  standalone  "));

            assertThat(note.lines().get(0).role()).isEqualTo(LineRole.STANDALONE);
        }

        @Test
        @DisplayName("rejects an unknown lowercase line role")
        void toDomain_rejects_an_unknown_lowercase_line_role() {
            SalesNoteDto dto = noteDtoWithRole("bundle");

            assertThatThrownBy(() -> mapper.toDomain(dto))
                    .isInstanceOf(InvalidSalesNoteValueException.class)
                    .hasMessageContaining("lines.hierarchy.role");
        }

        @Test
        @DisplayName("rejects an unknown lowercase billing type")
        void toDomain_rejects_an_unknown_lowercase_billing_type() {
            SalesNoteDto dto = noteDtoWithBillingType("fortnightly");

            assertThatThrownBy(() -> mapper.toDomain(dto))
                    .isInstanceOf(InvalidSalesNoteValueException.class)
                    .hasMessageContaining("billingType");
        }
    }

    @Nested
    @DisplayName("Traceability")
    class Traceability {

        @Test
        @DisplayName("maps the serial numbers of a tracked line")
        void toDomain_maps_serial_numbers() {
            SalesNote note = mapper.toDomain(serialNumbersDto());

            SalesNoteLine line = note.lines().get(0);
            assertThat(line.serialNumbers()).hasSize(2);
            assertThat(line.serialNumbers().get(0).value()).isEqualTo("SN-1");
            assertThat(line.serialNumbers().get(1).value()).isEqualTo("SN-2");
        }

        @Test
        @DisplayName("maps the batch allocations of a tracked line")
        void toDomain_maps_batch_allocations() {
            SalesNote note = mapper.toDomain(batchesDto());

            SalesNoteLine line = note.lines().get(0);
            assertThat(line.batches()).hasSize(2);
            assertThat(line.batches().get(0).batchNumber().value()).isEqualTo("BATCH-1");
            assertThat(line.batches().get(0).quantity().value()).isEqualByComparingTo("1.000");
            assertThat(line.batches().get(1).batchNumber().value()).isEqualTo("BATCH-2");
            assertThat(line.batches().get(1).quantity().value()).isEqualByComparingTo("2.000");
        }
    }

    @Nested
    @DisplayName("DomainErrors")
    class DomainErrors {

        @Test
        @DisplayName("rejects an unknown billing series")
        void toDomain_rejects_an_unknown_billing_series() {
            SalesNoteDto dto = noteDto("UNKNOWN", List.of(standaloneLine("10.00", "20.00", "2.000")),
                    totals("40.00", "8.40", "48.40"));

            assertThatThrownBy(() -> mapper.toDomain(dto))
                    .isInstanceOf(InvalidSalesNoteValueException.class);
        }

        @Test
        @DisplayName("rejects an unknown VAT type")
        void toDomain_rejects_an_unknown_vat_type() {
            SalesNoteDto dto = noteDto(List.of(lineWithVatType("X")), totals("40.00", "8.40", "48.40"));

            assertThatThrownBy(() -> mapper.toDomain(dto))
                    .isInstanceOf(InvalidProductVatTypeException.class);
        }

        @Test
        @DisplayName("rejects an unknown billing type")
        void toDomain_rejects_an_unknown_billing_type() {
            SalesNoteDto dto = noteDtoWithBillingType("FORTNIGHTLY");

            assertThatThrownBy(() -> mapper.toDomain(dto))
                    .isInstanceOf(InvalidSalesNoteValueException.class)
                    .hasMessageContaining("billingType");
        }

        @Test
        @DisplayName("rejects an unknown line role")
        void toDomain_rejects_an_unknown_line_role() {
            SalesNoteDto dto = noteDto(List.of(lineWithRole("BUNDLE")),
                    totals("40.00", "8.40", "48.40"));

            assertThatThrownBy(() -> mapper.toDomain(dto))
                    .isInstanceOf(InvalidSalesNoteValueException.class)
                    .hasMessageContaining("lines.hierarchy.role");
        }

        @Test
        @DisplayName("rejects totals that do not match the lines")
        void toDomain_rejects_totals_that_do_not_match_the_lines() {
            SalesNoteDto dto = noteDto(List.of(standaloneLine("10.00", "25.00", "2.000")),
                    totals("40.00", "8.40", "48.40"));

            assertThatThrownBy(() -> mapper.toDomain(dto))
                    .isInstanceOf(InvalidSalesNoteValueException.class);
        }

        @Test
        @DisplayName("rejects a line with more serial numbers than units")
        void toDomain_rejects_a_line_with_more_serial_numbers_than_units() {
            SalesNoteDto dto = noteDto(List.of(standaloneLine("10.00", "20.00", "2.000",
                            List.of("SN-1", "SN-2", "SN-3"), null)),
                    totals("40.00", "8.40", "48.40"));

            assertThatThrownBy(() -> mapper.toDomain(dto))
                    .isInstanceOf(InvalidSalesNoteValueException.class);
        }

        @Test
        @DisplayName("rejects a line carrying serials and batches at the same time")
        void toDomain_rejects_a_line_carrying_serials_and_batches_at_the_same_time() {
            SalesNoteDto dto = noteDto(List.of(standaloneLine("10.00", "20.00", "2.000",
                            List.of("SN-1", "SN-2"),
                            List.of(new SalesNoteBatchAllocationDto("BATCH-1", new BigDecimal("1.000")),
                                    new SalesNoteBatchAllocationDto("BATCH-2", new BigDecimal("1.000"))))),
                    totals("40.00", "8.40", "48.40"));

            assertThatThrownBy(() -> mapper.toDomain(dto))
                    .isInstanceOf(InvalidSalesNoteValueException.class);
        }

        @Test
        @DisplayName("rejects a pack header without components")
        void toDomain_rejects_a_pack_header_without_components() {
            SalesNoteDto dto = noteDto(List.of(packHeaderLine()), totalsWithoutBreakdown("0.00", "0.00", "0.00"));

            assertThatThrownBy(() -> mapper.toDomain(dto))
                    .isInstanceOf(InvalidSalesNoteValueException.class);
        }

        @Test
        @DisplayName("rejects a pack component without parent")
        void toDomain_rejects_a_pack_component_without_parent() {
            SalesNoteDto dto = noteDto(List.of(packComponentWithoutParentLine()),
                    totals("40.00", "8.40", "48.40"));

            assertThatThrownBy(() -> mapper.toDomain(dto))
                    .isInstanceOf(InvalidSalesNoteException.class)
                    .hasMessageContaining("parentLineNumber");
        }

        @Test
        @DisplayName("rejects a line without the tax block")
        void toDomain_rejects_a_line_without_the_tax_block() {
            SalesNoteDto dto = noteDto(List.of(lineWithoutTaxInfo()), totals("40.00", "8.40", "48.40"));

            assertThatThrownBy(() -> mapper.toDomain(dto))
                    .isInstanceOf(InvalidSalesNoteException.class)
                    .satisfies(error -> assertThat(((InvalidSalesNoteException) error).fieldName())
                            .isEqualTo("lines.taxInfo"));
        }

        @Test
        @DisplayName("rejects a negative line amount")
        void toDomain_rejects_a_negative_line_amount() {
            SalesNoteDto dto = noteDto(List.of(standaloneLine("10.00", "20.00", "-2.000")),
                    totals("40.00", "8.40", "48.40"));

            assertThatThrownBy(() -> mapper.toDomain(dto))
                    .isInstanceOf(InvalidSalesNoteValueException.class);
        }
    }

    @Nested
    @DisplayName("ToDto (domain to DTO translation)")
    class ToDto {

        @Test
        @DisplayName("maps every field of the note back into the DTO")
        void toDto_maps_every_field_of_the_note() {
            SalesNoteDto dto = mapper.toDto(mapper.toDomain(happyPathDto()));

            assertThat(dto.exercise()).isEqualTo(2026);
            assertThat(dto.series()).isEqualTo("MAIN");
            assertThat(dto.number()).isEqualTo(42);
            assertThat(dto.dates().issueDate()).isEqualTo(LocalDate.of(2026, 1, 15));
            assertThat(dto.dates().deliveryDate()).isEqualTo(LocalDate.of(2026, 1, 20));
            assertThat(dto.dates().orderDate()).isEqualTo(LocalDate.of(2026, 1, 10));
            assertThat(dto.references().orderReference()).isEqualTo("ORD-1001");
            assertThat(dto.customer().code()).isEqualTo(1001);
            assertThat(dto.customer().tradeName()).isEqualTo("Cliente Uno S.L.");
            assertThat(dto.commercialAgent()).isEqualTo("Agente Comercial");
            assertThat(dto.paymentMethod().paymentMethod()).isEqualTo("Transferencia Bancaria");
            assertThat(dto.paymentMethod().paymentDays()).containsExactly(10, 20);
            assertThat(dto.paymentMethod().intervalDays()).isEqualTo(30);
            assertThat(dto.paymentMethod().numberOfPayments()).isEqualTo(2);
            assertThat(dto.billingType()).isEqualTo("MONTHLY");
            assertThat(dto.taxConfiguration().vatRegime()).isEqualTo("R1");
            assertThat(dto.taxConfiguration().vatExemption()).isEqualTo("NONE");
            assertThat(dto.taxConfiguration().vatRates()).hasSize(1);
            assertThat(dto.taxConfiguration().vatRates().get(0).vatType()).isEqualTo("STANDARD");
            assertThat(dto.taxConfiguration().vatRates().get(0).rate()).isEqualByComparingTo("21.00");
            assertThat(dto.taxConfiguration().withholding()).isNull();
            assertThat(dto.totals().taxableBase()).isEqualByComparingTo("40.00");
            assertThat(dto.totals().taxAmount()).isEqualByComparingTo("8.40");
            assertThat(dto.totals().withholdingAmount()).isEqualByComparingTo("0.00");
            assertThat(dto.totals().total()).isEqualByComparingTo("48.40");
            assertThat(dto.totals().breakdown()).hasSize(1);
            assertThat(dto.totals().breakdown().get(0).vatType()).isEqualTo("STANDARD");
            assertThat(dto.totals().breakdown().get(0).percentage()).isEqualByComparingTo("21.00");
            assertThat(dto.totals().breakdown().get(0).taxableBase()).isEqualByComparingTo("40.00");
            assertThat(dto.totals().breakdown().get(0).taxAmount()).isEqualByComparingTo("8.40");
            assertThat(dto.totals().breakdown().get(0).totalAmount()).isEqualByComparingTo("48.40");
            assertThat(dto.shippingDetails().transportType()).isEqualTo("PAID");
            assertThat(dto.shippingDetails().deliveryAddress().city()).isEqualTo("A Coruña");
            assertThat(dto.shippingDetails().deliveryAddress().country().countryCode()).isEqualTo("ES");
            assertThat(dto.shippingDetails().carrier().code()).isEqualTo(7);
            assertThat(dto.shippingDetails().carrier().name()).isEqualTo("Transportista Rápido");
            assertThat(dto.shippingDetails().packageCount()).isEqualTo(3);
            assertThat(dto.shippingDetails().weight()).isEqualByComparingTo("12.500");
            assertThat(dto.shippingDetails().tracking().code()).isEqualTo("TRK-001");
            assertThat(dto.shippingDetails().tracking().url()).isEqualTo("https://tracking.example/TRK-001");
            assertThat(dto.shippingDetails().freightCost()).isNull();
            assertThat(dto.observations().publicObservations()).isEqualTo("Observación visible");
            assertThat(dto.observations().internalObservations()).isEqualTo("Observación interna");
            assertThat(dto.currency().currency()).isEqualTo("EUR");
            assertThat(dto.currency().exchangeRate()).isEqualByComparingTo("1");
            assertThat(dto.lines()).hasSize(1);
        }

        @Test
        @DisplayName("maps every field of a line back into the DTO")
        void toDto_maps_every_field_of_a_line() {
            SalesNoteDto dto = mapper.toDto(mapper.toDomain(happyPathDto()));

            SalesNoteLineDto line = dto.lines().get(0);
            assertThat(line.hierarchy().lineNumber()).isEqualTo(1);
            assertThat(line.hierarchy().role()).isEqualTo("STANDALONE");
            assertThat(line.hierarchy().parentLineNumber()).isNull();
            assertThat(line.hierarchy().mainComponent()).isFalse();
            assertThat(line.sku()).isEqualTo("SKU-0001");
            assertThat(line.description()).isEqualTo("Producto A");
            assertThat(line.weight()).isEqualByComparingTo("1.500");
            assertThat(line.intrastatCode()).isEqualTo("8471");
            assertThat(line.quantity()).isEqualByComparingTo("2.000");
            assertThat(line.warranty().type()).isEqualTo("STANDARD");
            assertThat(line.warranty().days()).isEqualTo(365);
            assertThat(line.pricing().unitCost()).isEqualByComparingTo("10.00");
            assertThat(line.pricing().unitPrice()).isEqualByComparingTo("20.00");
            assertThat(line.pricing().discount().kind()).isEqualTo("NONE");
            assertThat(line.taxInfo().vatType()).isEqualTo("STANDARD");
            assertThat(line.taxInfo().vatRate()).isEqualByComparingTo("21.00");
            assertThat(line.serialNumbers()).isEmpty();
            assertThat(line.batches()).isEmpty();
        }

        @Test
        @DisplayName("maps the hierarchy of a pack with its parent line and its main component")
        void toDto_maps_the_hierarchy_of_a_pack() {
            SalesNoteDto dto = mapper.toDto(mapper.toDomain(packDto()));

            assertThat(dto.lines().get(0).hierarchy().role()).isEqualTo("PACK_HEADER");
            assertThat(dto.lines().get(0).hierarchy().parentLineNumber()).isNull();
            assertThat(dto.lines().get(1).hierarchy().role()).isEqualTo("PACK_COMPONENT");
            assertThat(dto.lines().get(1).hierarchy().parentLineNumber()).isEqualTo(1);
            assertThat(dto.lines().get(1).hierarchy().mainComponent()).isTrue();
            assertThat(dto.lines().get(2).hierarchy().mainComponent()).isFalse();
        }

        @Test
        @DisplayName("maps the traceability of a line")
        void toDto_maps_the_traceability_of_a_line() {
            SalesNoteDto serialNumbers = mapper.toDto(mapper.toDomain(serialNumbersDto()));
            SalesNoteDto batches = mapper.toDto(mapper.toDomain(batchesDto()));

            assertThat(serialNumbers.lines().get(0).serialNumbers()).containsExactly("SN-1", "SN-2");
            assertThat(batches.lines().get(0).batches()).hasSize(2);
            assertThat(batches.lines().get(0).batches().get(0).batchNumber()).isEqualTo("BATCH-1");
            assertThat(batches.lines().get(0).batches().get(0).quantity()).isEqualByComparingTo("1.000");
        }

        @Test
        @DisplayName("maps the absent values to null instead of throwing")
        void toDto_maps_the_absent_values_to_null() {
            SalesNote relaxed = new SalesNote(new SalesNoteId(null, null), null, null, null, null, null, null, null,
                    null, null, null, null, null,
                    List.of());

            SalesNoteDto dto = mapper.toDto(relaxed);

            assertThat(dto.exercise()).isNull();
            assertThat(dto.series()).isNull();
            assertThat(dto.number()).isNull();
            assertThat(dto.dates()).isNull();
            assertThat(dto.references()).isNull();
            assertThat(dto.customer()).isNull();
            assertThat(dto.commercialAgent()).isNull();
            assertThat(dto.paymentMethod()).isNull();
            assertThat(dto.billingType()).isNull();
            assertThat(dto.taxConfiguration()).isNull();
            assertThat(dto.totals()).isNull();
            assertThat(dto.shippingDetails()).isNull();
            assertThat(dto.observations()).isNull();
            assertThat(dto.currency()).isNull();
            assertThat(dto.lines()).isEmpty();
        }

        @Test
        @DisplayName("maps the absent values of a line to null instead of throwing")
        void toDto_maps_the_absent_values_of_a_line_to_null() {
            SalesNoteLine relaxed = new SalesNoteLine(null, null, null, null, null, null, null, null, null,
                    List.of(), List.of());
            SalesNote note = new SalesNote(new SalesNoteId(null, null), null, null, null, null, null, null, null, null,
                    null, null, null, null,
                    List.of(relaxed));

            SalesNoteDto dto = mapper.toDto(note);

            assertThat(dto.lines()).hasSize(1);
            assertThat(dto.lines().get(0).hierarchy()).isNull();
            assertThat(dto.lines().get(0).sku()).isNull();
            assertThat(dto.lines().get(0).intrastatCode()).isNull();
            assertThat(dto.lines().get(0).warranty()).isNull();
            assertThat(dto.lines().get(0).pricing()).isNull();
            assertThat(dto.lines().get(0).taxInfo()).isNull();
            assertThat(dto.lines().get(0).serialNumbers()).isEmpty();
            assertThat(dto.lines().get(0).batches()).isEmpty();
        }
    }

    private static SalesNoteDto happyPathDto() {
        return noteDto(List.of(standaloneLine("10.00", "20.00", "2.000")), totals("40.00", "8.40", "48.40"));
    }

    private static SalesNoteDto noteDtoWithoutLines() {
        return new SalesNoteDto(
                2026,
                "MAIN",
                42,
                dates(),
                new SalesNoteReferencesDto(null, null, null),
                new SalesNoteCustomerDto(1001, "Cliente Uno S.L."),
                null,
                null,
                null,
                new SalesNoteTaxConfigurationDto("R1", "NONE", List.of(), null),
                new SalesNoteTotalsDto(new BigDecimal("0.00"), new BigDecimal("0.00"),
                        new BigDecimal("0.00"), new BigDecimal("0.00"), List.of()),
                null,
                new SalesNoteObservationsDto(null, null),
                currency(),
                null);
    }

    private static SalesNoteDto noteDtoWithoutOptionalBlocks() {
        return new SalesNoteDto(
                2026,
                "MAIN",
                42,
                dates(),
                new SalesNoteReferencesDto(null, null, null),
                new SalesNoteCustomerDto(1001, "Cliente Uno S.L."),
                null,
                null,
                null,
                new SalesNoteTaxConfigurationDto("R1", "NONE", List.of(), null),
                totals("40.00", "8.40", "48.40"),
                null,
                new SalesNoteObservationsDto(null, null),
                currency(),
                List.of(standaloneLine("10.00", "20.00", "2.000")));
    }

    private static SalesNoteDto packDto() {
        return noteDto(List.of(
                        packHeaderLine(),
                        packComponentLine(2, "SKU-0002", "20.00", "40.00", Boolean.TRUE),
                        packComponentLine(3, "SKU-0003", "5.00", "10.00", null)),
                totals("50.00", "10.50", "60.50"));
    }

    private static SalesNoteDto serialNumbersDto() {
        return noteDto(List.of(standaloneLine("10.00", "20.00", "2.000",
                        List.of("SN-1", "SN-2"), null)),
                totals("40.00", "8.40", "48.40"));
    }

    private static SalesNoteDto batchesDto() {
        return noteDto(List.of(standaloneLine("4.00", "10.00", "3.000",
                        null,
                        List.of(new SalesNoteBatchAllocationDto("BATCH-1", new BigDecimal("1.000")),
                                new SalesNoteBatchAllocationDto("BATCH-2", new BigDecimal("2.000"))))),
                totals("30.00", "6.30", "36.30"));
    }

    private static SalesNoteDto noteDto(List<SalesNoteLineDto> lines, SalesNoteTotalsDto totals) {
        return noteDto("MAIN", lines, totals);
    }

    private static SalesNoteDto noteDto(String series, List<SalesNoteLineDto> lines, SalesNoteTotalsDto totals) {
        return noteDto(series, "MONTHLY", lines, totals);
    }

    private static SalesNoteDto noteDtoWithBillingType(String billingType) {
        return noteDto("MAIN", billingType, List.of(standaloneLine("10.00", "20.00", "2.000")),
                totals("40.00", "8.40", "48.40"));
    }

    private static SalesNoteDto noteDtoWithRole(String role) {
        return noteDto(List.of(lineWithRole(role)), totals("40.00", "8.40", "48.40"));
    }

    private static SalesNoteDto noteDtoWithVatExemption(String vatExemption) {
        return noteDto("MAIN", "MONTHLY", vatExemption, shippingDetails(),
                List.of(standaloneLine("10.00", "20.00", "2.000")), totals("40.00", "8.40", "48.40"));
    }

    private static SalesNoteDto noteDtoWithWarrantyType(String warrantyType) {
        return noteDto(List.of(lineWithWarrantyType(warrantyType)), totals("40.00", "8.40", "48.40"));
    }

    private static SalesNoteDto noteDtoWithDiscountKind(String discountKind) {
        return noteDto(List.of(lineWithDiscountKind(discountKind)), totals("40.00", "8.40", "48.40"));
    }

    private static SalesNoteDto noteDtoWithTransportType(String transportType) {
        return noteDto("MAIN", "MONTHLY", "NONE", shippingDetails(transportType),
                List.of(standaloneLine("10.00", "20.00", "2.000")), totals("40.00", "8.40", "48.40"));
    }

    private static SalesNoteDto packDtoWithRoles(String headerRole, String componentRole) {
        return noteDto(List.of(
                packHeaderLine(headerRole),
                packComponentLine(2, "SKU-0002", "20.00", "40.00", Boolean.TRUE, componentRole),
                packComponentLine(3, "SKU-0003", "5.00", "10.00", null, componentRole)),
                totals("50.00", "10.50", "60.50"));
    }

    private static SalesNoteDto noteDto(String series, String billingType, List<SalesNoteLineDto> lines,
                                        SalesNoteTotalsDto totals) {
        return noteDto(series, billingType, "NONE", shippingDetails(), lines, totals);
    }

    private static SalesNoteDto noteDto(String series, String billingType, String vatExemption,
                                        SalesNoteShippingDetailsDto shippingDetails,
                                        List<SalesNoteLineDto> lines, SalesNoteTotalsDto totals) {
        return new SalesNoteDto(
                2026,
                series,
                42,
                dates(),
                new SalesNoteReferencesDto("ORD-1001", "CUST-2001", "WEB-3001"),
                new SalesNoteCustomerDto(1001, "Cliente Uno S.L."),
                "Agente Comercial",
                new SalesNotePaymentMethodDto("Transferencia Bancaria", List.of(10, 20), 30, 2),
                billingType,
                new SalesNoteTaxConfigurationDto("R1", vatExemption,
                        List.of(new SalesNoteVatRateDto("STANDARD", new BigDecimal("21.00"))), null),
                totals,
                shippingDetails,
                new SalesNoteObservationsDto("Observación visible", "Observación interna"),
                currency(),
                lines);
    }

    private static SalesNoteTotalsDto totals(String taxableBase, String taxAmount, String total) {
        return new SalesNoteTotalsDto(new BigDecimal(taxableBase), new BigDecimal(taxAmount),
                new BigDecimal("0.00"), new BigDecimal(total),
                List.of(new SalesNoteVatBreakdownLineDto("STANDARD", new BigDecimal("21.00"),
                        new BigDecimal(taxableBase), new BigDecimal(taxAmount), new BigDecimal(total))));
    }

    private static SalesNoteTotalsDto totalsWithoutBreakdown(String taxableBase, String taxAmount,
                                                             String total) {
        return new SalesNoteTotalsDto(new BigDecimal(taxableBase), new BigDecimal(taxAmount),
                new BigDecimal("0.00"), new BigDecimal(total), List.of());
    }

    private static SalesNoteDatesDto dates() {
        return new SalesNoteDatesDto(LocalDate.of(2026, 1, 15), LocalDate.of(2026, 1, 20),
                LocalDate.of(2026, 1, 10));
    }

    private static SalesNoteCurrencyDto currency() {
        return new SalesNoteCurrencyDto("EUR", new BigDecimal("1.000000"));
    }

    private static SalesNoteShippingDetailsDto shippingDetails() {
        return shippingDetails("PAID");
    }

    private static SalesNoteShippingDetailsDto shippingDetails(String transportType) {
        return new SalesNoteShippingDetailsDto(transportType,
                new SalesNoteAddressDto("CL", "Río Condomiñas", "6", "4º", "E", "A Coruña", "15010",
                        "A Coruña", new CountryDto("ES", "España")),
                new SalesNoteCarrierDto(7, "Transportista Rápido"),
                3,
                new BigDecimal("12.500"),
                new SalesNoteTrackingDto("TRK-001", "https://tracking.example/TRK-001"),
                null);
    }

    private static SalesNoteLineDto standaloneLine(String unitCost, String unitPrice, String quantity) {
        return standaloneLine(unitCost, unitPrice, quantity, null, null);
    }

    private static SalesNoteLineDto standaloneLine(String unitCost, String unitPrice, String quantity,
                                                    List<String> serialNumbers,
                                                    List<SalesNoteBatchAllocationDto> batches) {
        return new SalesNoteLineDto(
                new SalesNoteLineHierarchyDto(1, "STANDALONE", null, null),
                "SKU-0001",
                "Producto A",
                new BigDecimal("1.500"),
                "8471",
                new BigDecimal(quantity),
                new SalesNoteWarrantyDto("STANDARD", 365),
                pricing(unitCost, unitPrice),
                new SalesNoteLineTaxInfoDto("STANDARD", new BigDecimal("21.00")),
                serialNumbers,
                batches);
    }

    private static SalesNoteLineDto lineWithoutTaxInfo() {
        return new SalesNoteLineDto(
                new SalesNoteLineHierarchyDto(1, "STANDALONE", null, null),
                "SKU-0001",
                "Producto A",
                new BigDecimal("1.500"),
                "8471",
                new BigDecimal("2.000"),
                new SalesNoteWarrantyDto("STANDARD", 365),
                pricing("10.00", "20.00"),
                null,
                null,
                null);
    }

    private static SalesNoteLineDto lineWithVatType(String vatType) {
        return new SalesNoteLineDto(
                new SalesNoteLineHierarchyDto(1, "STANDALONE", null, null),
                "SKU-0001",
                "Producto A",
                new BigDecimal("1.500"),
                "8471",
                new BigDecimal("2.000"),
                new SalesNoteWarrantyDto("STANDARD", 365),
                pricing("10.00", "20.00"),
                new SalesNoteLineTaxInfoDto(vatType, new BigDecimal("21.00")),
                null,
                null);
    }

    private static SalesNoteLineDto lineWithRole(String role) {
        return new SalesNoteLineDto(
                new SalesNoteLineHierarchyDto(1, role, null, null),
                "SKU-0001",
                "Producto A",
                new BigDecimal("1.500"),
                "8471",
                new BigDecimal("2.000"),
                new SalesNoteWarrantyDto("STANDARD", 365),
                pricing("10.00", "20.00"),
                new SalesNoteLineTaxInfoDto("STANDARD", new BigDecimal("21.00")),
                null,
                null);
    }

    private static SalesNoteLineDto lineWithWarrantyType(String warrantyType) {
        return new SalesNoteLineDto(
                new SalesNoteLineHierarchyDto(1, "STANDALONE", null, null),
                "SKU-0001",
                "Producto A",
                new BigDecimal("1.500"),
                "8471",
                new BigDecimal("2.000"),
                new SalesNoteWarrantyDto(warrantyType, 365),
                pricing("10.00", "20.00"),
                new SalesNoteLineTaxInfoDto("STANDARD", new BigDecimal("21.00")),
                null,
                null);
    }

    private static SalesNoteLineDto lineWithDiscountKind(String discountKind) {
        return new SalesNoteLineDto(
                new SalesNoteLineHierarchyDto(1, "STANDALONE", null, null),
                "SKU-0001",
                "Producto A",
                new BigDecimal("1.500"),
                "8471",
                new BigDecimal("2.000"),
                new SalesNoteWarrantyDto("STANDARD", 365),
                new SalesNoteLinePricingDto(new BigDecimal("10.00"), new BigDecimal("20.00"),
                        new SalesNoteLineDiscountDto(discountKind, null, null)),
                new SalesNoteLineTaxInfoDto("STANDARD", new BigDecimal("21.00")),
                null,
                null);
    }

    private static SalesNoteLineDto packHeaderLine() {
        return packHeaderLine("PACK_HEADER");
    }

    private static SalesNoteLineDto packHeaderLine(String role) {
        return new SalesNoteLineDto(
                new SalesNoteLineHierarchyDto(1, role, null, null),
                "PACK-0001",
                "Pack",
                new BigDecimal("0.000"),
                null,
                new BigDecimal("1.000"),
                new SalesNoteWarrantyDto("NONE", 0),
                pricing("0.00", "0.00"),
                new SalesNoteLineTaxInfoDto("STANDARD", new BigDecimal("21.00")),
                null,
                null);
    }

    private static SalesNoteLineDto packComponentLine(int lineNumber, String sku, String unitCost,
                                                      String unitPrice, Boolean mainComponent) {
        return packComponentLine(lineNumber, sku, unitCost, unitPrice, mainComponent, "PACK_COMPONENT");
    }

    private static SalesNoteLineDto packComponentLine(int lineNumber, String sku, String unitCost,
                                                      String unitPrice, Boolean mainComponent, String role) {
        return new SalesNoteLineDto(
                new SalesNoteLineHierarchyDto(lineNumber, role, 1, mainComponent),
                sku,
                "Componente",
                new BigDecimal("1.000"),
                null,
                new BigDecimal("1.000"),
                new SalesNoteWarrantyDto("NONE", 0),
                pricing(unitCost, unitPrice),
                new SalesNoteLineTaxInfoDto("STANDARD", new BigDecimal("21.00")),
                null,
                null);
    }

    private static SalesNoteLineDto packComponentWithoutParentLine() {
        return new SalesNoteLineDto(
                new SalesNoteLineHierarchyDto(1, "PACK_COMPONENT", null, null),
                "SKU-0002",
                "Componente",
                new BigDecimal("1.000"),
                null,
                new BigDecimal("1.000"),
                new SalesNoteWarrantyDto("NONE", 0),
                pricing("20.00", "40.00"),
                new SalesNoteLineTaxInfoDto("STANDARD", new BigDecimal("21.00")),
                null,
                null);
    }

    private static SalesNoteLinePricingDto pricing(String unitCost, String unitPrice) {
        return new SalesNoteLinePricingDto(new BigDecimal(unitCost), new BigDecimal(unitPrice),
                new SalesNoteLineDiscountDto("NONE", null, null));
    }
}
