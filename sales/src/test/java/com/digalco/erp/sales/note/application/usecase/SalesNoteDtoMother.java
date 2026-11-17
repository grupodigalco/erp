package com.digalco.erp.sales.note.application.usecase;

import com.digalco.erp.catalog.infrastructure.erp.wingest.testutil.ProductEntityMother;
import com.digalco.erp.sales.note.application.dto.SalesNoteAddressDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteCurrencyDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteCustomerDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDatesDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLineDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLineHierarchyDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLinePricingDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteLineTaxInfoDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteObservationsDto;
import com.digalco.erp.sales.note.application.dto.SalesNotePaymentMethodDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteShippingDetailsDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteReferencesDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteTaxConfigurationDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteTotalsDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteVatBreakdownLineDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteVatRateDto;
import com.digalco.erp.sales.note.application.dto.SalesNoteWarrantyDto;

import com.digalco.erp.shared.application.dto.CountryDto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// Builds the payload Datom sends for a sales note. The customer code is a parameter because
// the rule under test is about which customer the note points to.
final class SalesNoteDtoMother {

    static final int EXERCISE = 2026;

    static final String SERIES = "MAIN";

    static final int NUMBER = 42;

    static final String PAYMENT_METHOD_NAME = "Transfer";

    // The delivery address of the shipping fixtures: the postal code is the value Datom sent
    // and the country is the one whose catalogue policy applies.
    static final String SHIPPING_POSTAL_CODE = "1501";

    static final String SHIPPING_COUNTRY_CODE = "ES";

    static final String SHIPPING_COUNTRY_NAME = "España";

    private SalesNoteDtoMother() {
    }

    static SalesNoteDto aNoteDto(int customerCode) {
        return aNoteDto(customerCode, currency());
    }

    static SalesNoteDto aNoteDtoWithoutCurrency(int customerCode) {
        return aNoteDto(customerCode, null);
    }

    // The payment method is optional in the contract, so a note may arrive without it.
    static SalesNoteDto aNoteDtoWithoutPaymentMethod(int customerCode) {
        return new SalesNoteDto(
                EXERCISE,
                SERIES,
                NUMBER,
                new SalesNoteDatesDto(LocalDate.of(2026, 1, 15), null, LocalDate.of(2026, 1, 10)),
                new SalesNoteReferencesDto(null, null, null),
                new SalesNoteCustomerDto(customerCode, "Cliente Uno S.L."),
                null,
                null,
                null,
                new SalesNoteTaxConfigurationDto("R1", "NONE", List.of(), null),
                totalsWithOneLine(),
                null,
                new SalesNoteObservationsDto(null, null),
                currency(),
                List.of(aLineDtoWithSku(1, ProductEntityMother.CANONICAL_SKU)));
    }

    // A note with one line, so the fixture can assert on the line table (albfacli)
    // and not only on the header table (albfacca). The totals are the ones the
    // aggregate demands for that line: base 100.00, quota 21.00, total 121.00.
    static SalesNoteDto aNoteDtoWithOneLine(int customerCode) {
        return new SalesNoteDto(
                EXERCISE,
                SERIES,
                NUMBER,
                new SalesNoteDatesDto(LocalDate.of(2026, 1, 15), null, LocalDate.of(2026, 1, 10)),
                new SalesNoteReferencesDto(null, null, null),
                new SalesNoteCustomerDto(customerCode, "Cliente Uno S.L."),
                null,
                new SalesNotePaymentMethodDto(PAYMENT_METHOD_NAME, List.of(10, 20), 30, 2),
                null,
                new SalesNoteTaxConfigurationDto("R1", "NONE", List.of(), null),
                totalsWithOneLine(),
                null,
                new SalesNoteObservationsDto(null, null),
                currency(),
                List.of(aLineDtoWithSku(1, ProductEntityMother.CANONICAL_SKU)));
    }

    // A note with one line and the VAT rate of the category declared in the document, so the
    // rehydrated line carries the rate of its category.
    static SalesNoteDto aNoteDtoWithOneLineAndVatRates(int customerCode) {
        return new SalesNoteDto(
                EXERCISE,
                SERIES,
                NUMBER,
                new SalesNoteDatesDto(LocalDate.of(2026, 1, 15), null, LocalDate.of(2026, 1, 10)),
                new SalesNoteReferencesDto(null, null, null),
                new SalesNoteCustomerDto(customerCode, "Cliente Uno S.L."),
                null,
                new SalesNotePaymentMethodDto(PAYMENT_METHOD_NAME, List.of(10, 20), 30, 2),
                null,
                new SalesNoteTaxConfigurationDto("R1", "NONE",
                        List.of(new SalesNoteVatRateDto("STANDARD", new BigDecimal("21.00"))), null),
                totalsWithOneLine(),
                null,
                new SalesNoteObservationsDto(null, null),
                currency(),
                List.of(aLineDtoWithSku(1, ProductEntityMother.CANONICAL_SKU)));
    }

    // A note with shipping details: the delivery address carries the postal code that the rule
    // under test resolves against the catalogue.
    static SalesNoteDto aNoteDtoWithShippingAddress(int customerCode, String postalCode) {
        return new SalesNoteDto(
                EXERCISE,
                SERIES,
                NUMBER,
                new SalesNoteDatesDto(LocalDate.of(2026, 1, 15), null, LocalDate.of(2026, 1, 10)),
                new SalesNoteReferencesDto(null, null, null),
                new SalesNoteCustomerDto(customerCode, "Cliente Uno S.L."),
                null,
                new SalesNotePaymentMethodDto(PAYMENT_METHOD_NAME, List.of(10, 20), 30, 2),
                null,
                new SalesNoteTaxConfigurationDto("R1", "NONE", List.of(), null),
                totalsWithOneLine(),
                shippingDetails(postalCode),
                new SalesNoteObservationsDto(null, null),
                currency(),
                List.of(aLineDtoWithSku(1, ProductEntityMother.CANONICAL_SKU)));
    }

    private static SalesNoteShippingDetailsDto shippingDetails(String postalCode) {
        return new SalesNoteShippingDetailsDto(
                "PAID",
                new SalesNoteAddressDto("CL", "Río Condomiñas", "6", "4º", "E", "A Coruña", postalCode,
                        "A Coruña", new CountryDto(SHIPPING_COUNTRY_CODE, SHIPPING_COUNTRY_NAME)),
                null,
                null,
                null,
                null,
                null);
    }

    // The sku is a parameter because the rule under test is about which product the line points to.
    static SalesNoteDto aNoteDtoWithSku(int customerCode, String sku) {
        return new SalesNoteDto(
                EXERCISE,
                SERIES,
                NUMBER,
                new SalesNoteDatesDto(LocalDate.of(2026, 1, 15), null, LocalDate.of(2026, 1, 10)),
                new SalesNoteReferencesDto(null, null, null),
                new SalesNoteCustomerDto(customerCode, "Cliente Uno S.L."),
                null,
                new SalesNotePaymentMethodDto(PAYMENT_METHOD_NAME, List.of(10, 20), 30, 2),
                null,
                new SalesNoteTaxConfigurationDto("R1", "NONE", List.of(), null),
                totalsWithOneLine(),
                null,
                new SalesNoteObservationsDto(null, null),
                currency(),
                List.of(aLineDtoWithSku(1, sku)));
    }

    private static SalesNoteLineDto aLineDtoWithSku(int lineNumber, String sku) {
        return new SalesNoteLineDto(
                new SalesNoteLineHierarchyDto(lineNumber, "STANDALONE", null, null),
                sku,
                "Description " + lineNumber,
                new BigDecimal("1.000"),
                null,
                new BigDecimal("1"),
                new SalesNoteWarrantyDto("NONE", 0),
                new SalesNoteLinePricingDto(new BigDecimal("60.00"), new BigDecimal("100.00"), null),
                new SalesNoteLineTaxInfoDto("STANDARD", new BigDecimal("21.00")),
                List.of(),
                List.of());
    }

    // The payment method name is a parameter because the rule under test is about which
    // payment method the note points to.
    static SalesNoteDto aNoteDtoWithPaymentMethod(int customerCode, String paymentMethodName) {
        return new SalesNoteDto(
                EXERCISE,
                SERIES,
                NUMBER,
                new SalesNoteDatesDto(LocalDate.of(2026, 1, 15), null, LocalDate.of(2026, 1, 10)),
                new SalesNoteReferencesDto(null, null, null),
                new SalesNoteCustomerDto(customerCode, "Cliente Uno S.L."),
                null,
                new SalesNotePaymentMethodDto(paymentMethodName, List.of(10, 20), 30, 2),
                null,
                new SalesNoteTaxConfigurationDto("R1", "NONE", List.of(), null),
                totalsWithOneLine(),
                null,
                new SalesNoteObservationsDto(null, null),
                currency(),
                List.of(aLineDtoWithSku(1, ProductEntityMother.CANONICAL_SKU)));
    }

    private static SalesNoteDto aNoteDto(int customerCode, SalesNoteCurrencyDto currency) {
        return new SalesNoteDto(
                EXERCISE,
                SERIES,
                NUMBER,
                new SalesNoteDatesDto(LocalDate.of(2026, 1, 15), null, LocalDate.of(2026, 1, 10)),
                new SalesNoteReferencesDto(null, null, null),
                new SalesNoteCustomerDto(customerCode, "Cliente Uno S.L."),
                null,
                new SalesNotePaymentMethodDto(PAYMENT_METHOD_NAME, List.of(10, 20), 30, 2),
                null,
                new SalesNoteTaxConfigurationDto("R1", "NONE", List.of(), null),
                totalsWithOneLine(),
                null,
                new SalesNoteObservationsDto(null, null),
                currency,
                List.of(aLineDtoWithSku(1, ProductEntityMother.CANONICAL_SKU)));
    }

    // The totals of a note with one line: the line explains the whole taxable base, so the
    // aggregate coherence rules hold for every fixture of this mother.
    private static SalesNoteTotalsDto totalsWithOneLine() {
        return new SalesNoteTotalsDto(new BigDecimal("100.00"), new BigDecimal("21.00"),
                new BigDecimal("0.00"), new BigDecimal("121.00"),
                List.of(new SalesNoteVatBreakdownLineDto("STANDARD", new BigDecimal("21.00"),
                        new BigDecimal("100.00"), new BigDecimal("21.00"), new BigDecimal("121.00"))));
    }

    private static SalesNoteCurrencyDto currency() {
        return new SalesNoteCurrencyDto("EUR", new BigDecimal("1.000000"));
    }
}
