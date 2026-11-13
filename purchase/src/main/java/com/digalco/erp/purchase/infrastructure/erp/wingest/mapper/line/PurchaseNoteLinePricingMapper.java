package com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.line;

import com.digalco.erp.purchase.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.domain.model.vo.MonetaryAmount;
import com.digalco.erp.purchase.infrastructure.erp.wingest.entity.PurchaseNoteLineEntity;
import com.digalco.erp.purchase.infrastructure.erp.wingest.entity.PurchaseNoteLineEntityPricing;
import com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.PurchaseNoteDefaults;

import java.math.BigDecimal;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;

public final class PurchaseNoteLinePricingMapper {

    // The domain does not transport a VAT category, so the column keeps the empty category.
    private static final String VAT_CATEGORY = "";

    private PurchaseNoteLinePricingMapper() {
    }

    public static void toEntity(PurchaseNoteLineEntity entity, PurchaseNoteLine line) {
        PurchaseNoteLineEntityPricing target = entity.getPricing();
        // The amount columns are numeric(19,6): the amounts are written with the scale of the
        // column, exactly like the header writes them, so the stored value and the value the
        // bridge holds are the same number.
        target.setPre(amount(line == null ? null : line.unitPrice()));
        target.setPrecos(amount(line == null ? null : line.unitPrice()));
        target.setSubtot(amount(line == null ? null : line.taxableAmount()));
        // The domain carries no discount, so the column keeps the zero of the statement.
        target.setTandto(DecimalScales.zero(PurchaseNoteDefaults.DISCOUNT_PERCENTAGE_SCALE));
        target.setTipivaart(VAT_CATEGORY);
    }

    // An absent amount is written as the zero of the column, never as null: the column is not
    // nullable and the read path must always find a number in it.
    private static BigDecimal amount(MonetaryAmount value) {
        if (value == null || value.value() == null) {
            return DecimalScales.zero(DecimalScales.COLUMN_SCALE);
        }
        return DecimalScales.scale(value.value(), DecimalScales.COLUMN_SCALE);
    }
}
