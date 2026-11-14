package com.digalco.erp.purchase.application;

import com.digalco.erp.purchase.application.dto.PurchaseNoteCommand;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// The canonical purchase note command the application tests build on. It is the payload of a
// coherent document: one line, one VAT bracket and no withholding.
public final class PurchaseNoteCommandFixtures {

    public static final int EXERCISE = 2026;

    public static final int NOTE_NUMBER = 42;

    public static final String PAYMENT_METHOD_NAME = "Contado";

    public static PurchaseNoteCommand aCommand() {
        return aCommand(EXERCISE, NOTE_NUMBER);
    }

    public static PurchaseNoteCommand aCommand(int exercise, int number) {
        return new PurchaseNoteCommand(
                exercise,
                "MAIN",
                number,
                new PurchaseNoteCommand.Dates(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 5),
                        LocalDate.of(2026, 2, 25)),
                new PurchaseNoteCommand.References(null, null, null),
                new PurchaseNoteCommand.Provider(42, "Proveedor Uno"),
                null,
                new PurchaseNoteCommand.PaymentMethod(PAYMENT_METHOD_NAME, null, null, null),
                null,
                new PurchaseNoteCommand.TaxConfiguration("R1", "NONE",
                        List.of(new PurchaseNoteCommand.VatRate("STANDARD", new BigDecimal("21.00"))), null),
                new PurchaseNoteCommand.Totals(new BigDecimal("30.00"), new BigDecimal("6.30"),
                        new BigDecimal("0.00"), new BigDecimal("36.30"),
                        List.of(new PurchaseNoteCommand.BreakdownLine("STANDARD", new BigDecimal("21.00"),
                                new BigDecimal("30.00"), new BigDecimal("6.30"), new BigDecimal("36.30")))),
                null,
                new PurchaseNoteCommand.Observations(null, null),
                new PurchaseNoteCommand.Currency("EUR", null),
                List.of(aLine()));
    }

    public static PurchaseNoteCommand.Line aLine() {
        return new PurchaseNoteCommand.Line(
                1,
                "ART-1",
                "Materia prima",
                new BigDecimal("1.500"),
                new BigDecimal("2.000"),
                -1,
                new PurchaseNoteCommand.Pricing(new BigDecimal("10.00"), new BigDecimal("15.00"),
                        new PurchaseNoteCommand.Discount("NONE", null, null)),
                new PurchaseNoteCommand.TaxInfo("STANDARD", new BigDecimal("21.00")),
                List.of(),
                List.of());
    }

    private PurchaseNoteCommandFixtures() {
    }
}
