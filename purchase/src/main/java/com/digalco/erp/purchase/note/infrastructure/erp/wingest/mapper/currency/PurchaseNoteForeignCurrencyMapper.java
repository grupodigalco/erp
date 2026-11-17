package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.currency;

import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentTotals;
import com.digalco.erp.purchase.note.domain.model.vo.ShippingDetails;
import com.digalco.erp.purchase.note.domain.model.vo.VatBreakdownLine;
import com.digalco.erp.purchase.note.domain.model.vo.Withholding;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntityForeignCurrency;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.PurchaseNoteVatTramos;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;

import java.math.BigDecimal;
import java.util.List;

public final class PurchaseNoteForeignCurrencyMapper {

    private PurchaseNoteForeignCurrencyMapper() {
    }

    public static void toEntity(PurchaseNoteEntity entity, PurchaseNote note) {
        PurchaseNoteEntityForeignCurrency target = groupOf(entity);
        if (!hasForeignCurrency(note)) {
            // The Wingest DDL forbids null in these columns, so a document without foreign
            // currency persists zero: the currency of the document is what tells the reader
            // that the group is absent.
            clearForeignCurrency(target);
            return;
        }
        writeForeignCurrency(target, note);
    }

    // The *div columns hold the amounts of the previous version of the document, so an update
    // clears them to zero when the new document has no foreign currency.
    public static void updateEntity(PurchaseNoteEntity entity, PurchaseNote note) {
        toEntity(entity, note);
    }

    // The div columns of a EUR document hold zero (the DDL forbids null), and zero is not an
    // amount: for EUR the amounts live in the base columns, and the currency of the document
    // is what tells the reader which group owns the amounts.
    public static BigDecimal toDomainAmount(Currency currency, BigDecimal baseAmount, BigDecimal foreignAmount) {
        if (currency == Currency.EUR) {
            return baseAmount;
        }
        return foreignAmount;
    }

    // A row written with nulls comes back from the database without the group, so the mapper
    // owns the group and recreates it instead of trusting the caller to have restored it.
    private static PurchaseNoteEntityForeignCurrency groupOf(PurchaseNoteEntity entity) {
        PurchaseNoteEntityForeignCurrency target = entity.getForeignCurrency();
        if (target == null) {
            target = new PurchaseNoteEntityForeignCurrency();
            entity.setForeignCurrency(target);
        }
        return target;
    }

    private static boolean hasForeignCurrency(PurchaseNote note) {
        return note.currency() != null && note.currency().currency() != Currency.EUR;
    }

    private static void writeForeignCurrency(PurchaseNoteEntityForeignCurrency target, PurchaseNote note) {
        DocumentTotals totals = note.totals();
        Withholding withholding = note.taxConfiguration() == null ? null : note.taxConfiguration().withholding();

        target.setTotdiv(DecimalScales.scale(totals.total().value(), DecimalScales.COLUMN_SCALE));
        target.setDesprodiv(DecimalScales.zero(DecimalScales.COLUMN_SCALE));
        target.setGasfindiv(freightCost(note));
        target.setImppordiv(DecimalScales.zero(DecimalScales.COLUMN_SCALE));
        // PUNVERDIV is an amount column and the domain has no source for it: the honest value is
        // zero. The exchange rate travels in ULTVAL and in DocumentCurrency, so nobody should
        // turn this column back into a rate.
        target.setPunverdiv(DecimalScales.zero(DecimalScales.COLUMN_SCALE));
        target.setImpirpfdiv(withholding == null || withholding.amount() == null
                ? DecimalScales.zero(DecimalScales.COLUMN_SCALE)
                : DecimalScales.scale(withholding.amount().value(), DecimalScales.COLUMN_SCALE));
        target.setIbirpfdiv(withholding == null || withholding.base() == null
                ? DecimalScales.zero(DecimalScales.COLUMN_SCALE)
                : DecimalScales.scale(withholding.base().value(), DecimalScales.COLUMN_SCALE));

        BigDecimal[] bases = PurchaseNoteVatTramos.taxableBasesByTramo(breakdown(totals));
        BigDecimal[] taxes = PurchaseNoteVatTramos.taxAmountsByTramo(breakdown(totals));
        for (int tramo = 1; tramo <= PurchaseNoteVatTramos.TRAMO_COUNT; tramo++) {
            setImpbasDiv(target, tramo, DecimalScales.scale(bases[tramo - 1], DecimalScales.COLUMN_SCALE));
            setImpivaDiv(target, tramo, DecimalScales.scale(taxes[tramo - 1], DecimalScales.COLUMN_SCALE));
            setImprecDiv(target, tramo, DecimalScales.zero(DecimalScales.COLUMN_SCALE));
        }
    }

    private static void clearForeignCurrency(PurchaseNoteEntityForeignCurrency target) {
        target.setTotdiv(DecimalScales.zero(DecimalScales.COLUMN_SCALE));
        target.setDesprodiv(DecimalScales.zero(DecimalScales.COLUMN_SCALE));
        target.setGasfindiv(DecimalScales.zero(DecimalScales.COLUMN_SCALE));
        target.setImppordiv(DecimalScales.zero(DecimalScales.COLUMN_SCALE));
        target.setPunverdiv(DecimalScales.zero(DecimalScales.COLUMN_SCALE));
        target.setImpirpfdiv(DecimalScales.zero(DecimalScales.COLUMN_SCALE));
        target.setIbirpfdiv(DecimalScales.zero(DecimalScales.COLUMN_SCALE));
        for (int tramo = 1; tramo <= PurchaseNoteVatTramos.TRAMO_COUNT; tramo++) {
            setImpbasDiv(target, tramo, DecimalScales.zero(DecimalScales.COLUMN_SCALE));
            setImpivaDiv(target, tramo, DecimalScales.zero(DecimalScales.COLUMN_SCALE));
            setImprecDiv(target, tramo, DecimalScales.zero(DecimalScales.COLUMN_SCALE));
        }
    }

    private static List<VatBreakdownLine> breakdown(DocumentTotals totals) {
        return totals == null ? null : totals.breakdown();
    }

    private static BigDecimal freightCost(PurchaseNote note) {
        ShippingDetails shippingDetails = note.shippingDetails();
        if (shippingDetails == null || shippingDetails.freightCost() == null) {
            return DecimalScales.zero(DecimalScales.COLUMN_SCALE);
        }
        Amount freightCost = shippingDetails.freightCost();
        return DecimalScales.scale(freightCost.value(), DecimalScales.COLUMN_SCALE);
    }

    private static void setImpbasDiv(PurchaseNoteEntityForeignCurrency target, int tramo, BigDecimal value) {
        switch (tramo) {
            case 1 -> target.setImpbas1div(value);
            case 2 -> target.setImpbas2div(value);
            case 3 -> target.setImpbas3div(value);
            case 4 -> target.setImpbas4div(value);
            default -> target.setImpbas5div(value);
        }
    }

    private static void setImpivaDiv(PurchaseNoteEntityForeignCurrency target, int tramo, BigDecimal value) {
        switch (tramo) {
            case 1 -> target.setImpiva1div(value);
            case 2 -> target.setImpiva2div(value);
            case 3 -> target.setImpiva3div(value);
            case 4 -> target.setImpiva4div(value);
            default -> target.setImpiva5div(value);
        }
    }

    private static void setImprecDiv(PurchaseNoteEntityForeignCurrency target, int tramo, BigDecimal value) {
        switch (tramo) {
            case 1 -> target.setImprec1div(value);
            case 2 -> target.setImprec2div(value);
            case 3 -> target.setImprec3div(value);
            case 4 -> target.setImprec4div(value);
            default -> target.setImprec5div(value);
        }
    }
}
