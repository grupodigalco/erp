package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.line;

import com.digalco.erp.purchase.note.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteLineEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteLineEntityItem;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.PurchaseNoteDefaults;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.line.LineDescription;
import com.digalco.erp.shared.domain.valueobjects.money.DecimalScales;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;

import java.math.BigDecimal;

public final class PurchaseNoteLineItemMapper {

    // The domain does not transport a warehouse, so the column keeps the empty warehouse code,
    // exactly like the sales line does (ADR-063).
    private static final String WAREHOUSE_CODE = "";

    private PurchaseNoteLineItemMapper() {
    }

    public static void toEntity(PurchaseNoteLineEntity entity, PurchaseNoteLine line) {
        PurchaseNoteLineEntityItem target = entity.getItem();
        target.setCodart(sku(line));
        // The description is a derived field: the column of the ERP holds a hundred characters,
        // so a longer description is truncated instead of rejected (ADR-009).
        target.setDesmod(MappingUtils.truncate(description(line), PurchaseNoteDefaults.DESMOD_MAX));
        target.setCanped(quantity(line));
        target.setCanser(quantity(line));
        target.setCodalm(WAREHOUSE_CODE);
    }

    public static ProductSku toDomainSku(PurchaseNoteLineEntity entity) {
        PurchaseNoteLineEntityItem item = item(entity);
        if (item == null) {
            return null;
        }
        String code = MappingUtils.nullIfBlank(item.getCodart());
        return code == null ? null : new ProductSku(code);
    }

    public static LineDescription toDomainDescription(PurchaseNoteLineEntity entity) {
        PurchaseNoteLineEntityItem item = item(entity);
        if (item == null) {
            return null;
        }
        String description = MappingUtils.nullIfBlank(item.getDesmod());
        return description == null ? null : new LineDescription(description);
    }

    public static Quantity toDomainQuantity(PurchaseNoteLineEntity entity) {
        PurchaseNoteLineEntityItem item = item(entity);
        if (item == null) {
            return null;
        }
        BigDecimal quantity = item.getCanped();
        // The quantity of purchase keeps six decimals, the deliberate divergence of ADR-054 §2.3,
        // and the column carries exactly that scale: the value is rehydrated verbatim.
        return quantity == null ? null : new Quantity(quantity);
    }

    // The read path never throws: a line without its item group is a line without an article, a
    // description and a quantity, so every value is simply absent.
    private static PurchaseNoteLineEntityItem item(PurchaseNoteLineEntity entity) {
        return entity == null ? null : entity.getItem();
    }

    private static String sku(PurchaseNoteLine line) {
        if (line == null || line.sku() == null) {
            return "";
        }
        return line.sku().value();
    }

    // The description of the domain may be absent: the column is not nullable, so an absent
    // description is written as an empty text.
    private static String description(PurchaseNoteLine line) {
        if (line == null || line.description() == null) {
            return "";
        }
        return line.description().value();
    }

    // The quantity travels in the column with the physical scale of the column, not with the
    // domain scale of the quantity (ADR-054).
    private static BigDecimal quantity(PurchaseNoteLine line) {
        if (line == null || line.quantity() == null || line.quantity().value() == null) {
            return DecimalScales.zero(PurchaseNoteDefaults.QUANTITY_SCALE);
        }
        return DecimalScales.scale(line.quantity().value(), PurchaseNoteDefaults.QUANTITY_SCALE);
    }
}
