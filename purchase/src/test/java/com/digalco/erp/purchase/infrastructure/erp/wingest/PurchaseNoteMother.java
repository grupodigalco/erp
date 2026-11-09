package com.digalco.erp.purchase.infrastructure.erp.wingest;

import com.digalco.erp.purchase.domain.model.PurchaseNote;
import com.digalco.erp.purchase.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.domain.model.vo.MonetaryAmount;
import com.digalco.erp.purchase.domain.model.vo.PaymentMethodCode;
import com.digalco.erp.purchase.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.purchase.domain.model.vo.Quantity;
import com.digalco.erp.shared.domain.valueobjects.identity.Code;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// Fixtures of the purchase note: the notes the adapter tests persist and reconcile.
public final class PurchaseNoteMother {

    public static final int EXERCISE = 26;

    public static final int NOTE_NUMBER = 100;

    public static final int PROVIDER_CODE = 42;

    public static final String PAYMENT_METHOD_CODE = "C1";

    public static final LocalDate ISSUE_DATE = LocalDate.of(2026, 3, 1);

    private PurchaseNoteMother() {
    }

    public static PurchaseNote aNote() {
        return aNoteWithPaymentMethodCode(PAYMENT_METHOD_CODE);
    }

    public static PurchaseNote aNoteWithAnOversizedPaymentMethodCode() {
        return aNoteWithPaymentMethodCode("ABC");
    }

    private static PurchaseNote aNoteWithPaymentMethodCode(String paymentMethodCode) {
        return PurchaseNote.create(
                PurchaseNoteId.create(EXERCISE, NOTE_NUMBER),
                ISSUE_DATE,
                Code.create(PROVIDER_CODE),
                PaymentMethodCode.create(paymentMethodCode),
                MonetaryAmount.create(new BigDecimal("50.00")),
                MonetaryAmount.create(new BigDecimal("10.50")),
                MonetaryAmount.create(new BigDecimal("60.50")),
                List.of(
                        PurchaseNoteLine.create(1, "ART-1", Quantity.create(new BigDecimal("2.000000")),
                                MonetaryAmount.create(new BigDecimal("15.00")),
                                MonetaryAmount.create(new BigDecimal("30.00")), "raw material"),
                        PurchaseNoteLine.create(2, "ART-2", Quantity.create(new BigDecimal("1.000000")),
                                MonetaryAmount.create(new BigDecimal("20.00")),
                                MonetaryAmount.create(new BigDecimal("20.00")), null)));
    }

    public static PurchaseNote aNoteWithASingleLine() {
        return PurchaseNote.create(
                PurchaseNoteId.create(EXERCISE, NOTE_NUMBER),
                ISSUE_DATE,
                Code.create(PROVIDER_CODE),
                PaymentMethodCode.create(PAYMENT_METHOD_CODE),
                MonetaryAmount.create(new BigDecimal("30.00")),
                MonetaryAmount.create(new BigDecimal("6.30")),
                MonetaryAmount.create(new BigDecimal("36.30")),
                List.of(
                        PurchaseNoteLine.create(1, "ART-1", Quantity.create(new BigDecimal("2.000000")),
                                MonetaryAmount.create(new BigDecimal("15.00")),
                                MonetaryAmount.create(new BigDecimal("30.00")), "raw material")));
    }
}
