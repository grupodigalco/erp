package com.digalco.erp.purchase.note.application;

import com.digalco.erp.purchase.note.application.dto.PurchaseNoteDto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// The canonical purchase note command the application tests build on. It is the payload of a
// coherent document: one line, one VAT bracket and no withholding.
public final class PurchaseNoteDtoFixtures {

    public static final int EXERCISE = 2026;

    public static final int NOTE_NUMBER = 42;

    public static final String PAYMENT_METHOD_NAME = "Contado";

    public static PurchaseNoteDto aDto() {
        return aDto(EXERCISE, NOTE_NUMBER);
    }

    public static PurchaseNoteDto aDto(int exercise, int number) {
        return new PurchaseNoteDto(
                exercise,
                "MAIN",
                number,
                new PurchaseNoteDto.Dates(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 5),
                        LocalDate.of(2026, 2, 25)),
                new PurchaseNoteDto.References(null, null, null),
                new PurchaseNoteDto.Provider(42, "Proveedor Uno"),
                null,
                new PurchaseNoteDto.PaymentMethod(PAYMENT_METHOD_NAME, null, null, null),
                null,
                new PurchaseNoteDto.TaxConfiguration("R1", "NONE",
                        List.of(new PurchaseNoteDto.VatRate("STANDARD", new BigDecimal("21.00"))), null),
                new PurchaseNoteDto.Totals(new BigDecimal("30.00"), new BigDecimal("6.30"),
                        new BigDecimal("0.00"), new BigDecimal("36.30"),
                        List.of(new PurchaseNoteDto.BreakdownLine("STANDARD", new BigDecimal("21.00"),
                                new BigDecimal("30.00"), new BigDecimal("6.30"), new BigDecimal("36.30")))),
                null,
                new PurchaseNoteDto.Observations(null, null),
                new PurchaseNoteDto.Currency("EUR", null),
                List.of(aLine()));
    }

    public static PurchaseNoteDto.Line aLine() {
        return new PurchaseNoteDto.Line(
                1,
                "ART-1",
                "Materia prima",
                new BigDecimal("1.500"),
                new BigDecimal("2.000"),
                -1,
                new PurchaseNoteDto.Pricing(new BigDecimal("10.00"), new BigDecimal("15.00"),
                        new PurchaseNoteDto.Discount("NONE", null, null)),
                new PurchaseNoteDto.TaxInfo("STANDARD", new BigDecimal("21.00")),
                List.of(),
                List.of());
    }

    private PurchaseNoteDtoFixtures() {
    }
}
