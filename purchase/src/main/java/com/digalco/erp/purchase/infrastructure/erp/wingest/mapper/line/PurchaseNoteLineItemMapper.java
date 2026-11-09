package com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.line;

import com.digalco.erp.purchase.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.infrastructure.erp.wingest.entity.PurchaseNoteLineEntity;
import com.digalco.erp.purchase.infrastructure.erp.wingest.entity.PurchaseNoteLineEntityItem;
import com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.PurchaseNoteDefaults;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;

import java.math.BigDecimal;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;

public final class PurchaseNoteLineItemMapper {

    // The domain does not transport a warehouse, so the column keeps the empty warehouse code.
    private static final String WAREHOUSE_CODE = "";

    private PurchaseNoteLineItemMapper() {
    }

    public static void toEntity(PurchaseNoteLineEntity entity, PurchaseNoteLine line) {
        PurchaseNoteLineEntityItem target = entity.getItem();
        target.setCodart(line.productCode());
        target.setDesmod(MappingUtils.truncate(description(line), PurchaseNoteDefaults.DESMOD_MAX));
        target.setCanped(quantity(line));
        target.setCanser(quantity(line));
        target.setCodalm(WAREHOUSE_CODE);
    }

    // The description of the domain may be absent: the column is not nullable, so an absent
    // description is written as an empty text.
    private static String description(PurchaseNoteLine line) {
        if (line == null || line.description() == null) {
            return "";
        }
        return line.description();
    }

    private static BigDecimal quantity(PurchaseNoteLine line) {
        if (line == null || line.quantity() == null || line.quantity().value() == null) {
            return DecimalScales.zero(PurchaseNoteDefaults.QUANTITY_SCALE);
        }
        return DecimalScales.scale(line.quantity().value(), PurchaseNoteDefaults.QUANTITY_SCALE);
    }
}
