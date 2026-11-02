package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.currency;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentTotals;
import com.digalco.erp.sales.note.domain.valueobjects.ShippingDetails;
import com.digalco.erp.sales.note.domain.valueobjects.VatBreakdownLine;
import com.digalco.erp.sales.note.domain.valueobjects.Withholding;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityForeignCurrency;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteVatTramos;
import com.digalco.erp.shared.domain.valueobjects.money.Amount;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;

import java.math.BigDecimal;
import java.util.List;

public final class SalesNoteForeignCurrencyMapper {

    private SalesNoteForeignCurrencyMapper() {
    }

    public static void toEntity(SalesNoteEntity entity, SalesNote note) {
        SalesNoteEntityForeignCurrency target = groupOf(entity);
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
    public static void updateEntity(SalesNoteEntity entity, SalesNote note) {
        SalesNoteEntityForeignCurrency target = groupOf(entity);
        if (!hasForeignCurrency(note)) {
            clearForeignCurrency(target);
            return;
        }
        writeForeignCurrency(target, note);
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
    private static SalesNoteEntityForeignCurrency groupOf(SalesNoteEntity entity) {
        SalesNoteEntityForeignCurrency target = entity.getForeignCurrency();
        if (target == null) {
            target = new SalesNoteEntityForeignCurrency();
            entity.setForeignCurrency(target);
        }
        return target;
    }

    private static boolean hasForeignCurrency(SalesNote note) {
        return note.currency() != null && note.currency().currency() != Currency.EUR;
    }

    private static void writeForeignCurrency(SalesNoteEntityForeignCurrency target, SalesNote note) {
        DocumentTotals totals = note.totals();
        Withholding withholding = note.taxConfiguration() == null ? null : note.taxConfiguration().withholding();

        target.setTotdiv(SalesNoteDefaults.scale(totals.total().value(), SalesNoteDefaults.AMOUNT_SCALE));
        target.setDesprodiv(SalesNoteDefaults.zero(SalesNoteDefaults.AMOUNT_SCALE));
        target.setGasfindiv(freightCost(note));
        target.setImppordiv(SalesNoteDefaults.zero(SalesNoteDefaults.AMOUNT_SCALE));
        // PUNVERDIV is an amount column and the domain has no source for it (D6): the honest
        // value is zero. The exchange rate travels in ULTVAL and in DocumentCurrency, so nobody
        // should turn this column back into a rate.
        target.setPunverdiv(SalesNoteDefaults.zero(SalesNoteDefaults.AMOUNT_SCALE));
        target.setImpirpfdiv(withholding == null || withholding.amount() == null
                ? SalesNoteDefaults.zero(SalesNoteDefaults.AMOUNT_SCALE)
                : SalesNoteDefaults.scale(withholding.amount().value(), SalesNoteDefaults.AMOUNT_SCALE));
        target.setIbirpfdiv(withholding == null || withholding.base() == null
                ? SalesNoteDefaults.zero(SalesNoteDefaults.AMOUNT_SCALE)
                : SalesNoteDefaults.scale(withholding.base().value(), SalesNoteDefaults.AMOUNT_SCALE));

        BigDecimal[] bases = SalesNoteVatTramos.taxableBasesByTramo(breakdown(totals));
        BigDecimal[] taxes = SalesNoteVatTramos.taxAmountsByTramo(breakdown(totals));
        for (int tramo = 1; tramo <= SalesNoteVatTramos.TRAMO_COUNT; tramo++) {
            BigDecimal base = SalesNoteDefaults.scale(bases[tramo - 1], SalesNoteDefaults.AMOUNT_SCALE);
            BigDecimal tax = SalesNoteDefaults.scale(taxes[tramo - 1], SalesNoteDefaults.AMOUNT_SCALE);
            setImpbasDiv(target, tramo, base);
            setImpivaDiv(target, tramo, tax);
            setImprecDiv(target, tramo, SalesNoteDefaults.zero(SalesNoteDefaults.AMOUNT_SCALE));
        }
    }

    private static void clearForeignCurrency(SalesNoteEntityForeignCurrency target) {
        target.setTotdiv(SalesNoteDefaults.zero(SalesNoteDefaults.AMOUNT_SCALE));
        target.setDesprodiv(SalesNoteDefaults.zero(SalesNoteDefaults.AMOUNT_SCALE));
        target.setGasfindiv(SalesNoteDefaults.zero(SalesNoteDefaults.AMOUNT_SCALE));
        target.setImppordiv(SalesNoteDefaults.zero(SalesNoteDefaults.AMOUNT_SCALE));
        target.setPunverdiv(SalesNoteDefaults.zero(SalesNoteDefaults.AMOUNT_SCALE));
        target.setImpirpfdiv(SalesNoteDefaults.zero(SalesNoteDefaults.AMOUNT_SCALE));
        target.setIbirpfdiv(SalesNoteDefaults.zero(SalesNoteDefaults.AMOUNT_SCALE));
        for (int tramo = 1; tramo <= SalesNoteVatTramos.TRAMO_COUNT; tramo++) {
            setImpbasDiv(target, tramo, SalesNoteDefaults.zero(SalesNoteDefaults.AMOUNT_SCALE));
            setImpivaDiv(target, tramo, SalesNoteDefaults.zero(SalesNoteDefaults.AMOUNT_SCALE));
            setImprecDiv(target, tramo, SalesNoteDefaults.zero(SalesNoteDefaults.AMOUNT_SCALE));
        }
    }

    private static List<VatBreakdownLine> breakdown(DocumentTotals totals) {
        return totals == null ? null : totals.breakdown();
    }

    private static BigDecimal freightCost(SalesNote note) {
        ShippingDetails shippingDetails = note.shippingDetails();
        if (shippingDetails == null || shippingDetails.freightCost() == null) {
            return SalesNoteDefaults.zero(SalesNoteDefaults.AMOUNT_SCALE);
        }
        Amount freightCost = shippingDetails.freightCost();
        return SalesNoteDefaults.scale(freightCost.value(), SalesNoteDefaults.AMOUNT_SCALE);
    }

    private static void setImpbasDiv(SalesNoteEntityForeignCurrency target, int tramo, BigDecimal value) {
        switch (tramo) {
            case 1 -> target.setImpbas1div(value);
            case 2 -> target.setImpbas2div(value);
            case 3 -> target.setImpbas3div(value);
            case 4 -> target.setImpbas4div(value);
            default -> target.setImpbas5div(value);
        }
    }

    private static void setImpivaDiv(SalesNoteEntityForeignCurrency target, int tramo, BigDecimal value) {
        switch (tramo) {
            case 1 -> target.setImpiva1div(value);
            case 2 -> target.setImpiva2div(value);
            case 3 -> target.setImpiva3div(value);
            case 4 -> target.setImpiva4div(value);
            default -> target.setImpiva5div(value);
        }
    }

    private static void setImprecDiv(SalesNoteEntityForeignCurrency target, int tramo, BigDecimal value) {
        switch (tramo) {
            case 1 -> target.setImprec1div(value);
            case 2 -> target.setImprec2div(value);
            case 3 -> target.setImprec3div(value);
            case 4 -> target.setImprec4div(value);
            default -> target.setImprec5div(value);
        }
    }
}
