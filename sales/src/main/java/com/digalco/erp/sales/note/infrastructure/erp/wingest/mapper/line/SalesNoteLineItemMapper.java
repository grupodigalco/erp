package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.line;

import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.sales.note.domain.valueobjects.LineDescription;
import com.digalco.erp.sales.note.domain.valueobjects.Quantity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntityItem;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.shared.domain.valueobjects.fiscal.IntrastatCode;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

public final class SalesNoteLineItemMapper {

    // The article code Wingest uses when the line carries no usable article: the column is not
    // nullable, so the bridge writes this placeholder instead of an empty text.
    private static final String ARTICLE_CODE_FALLBACK = "000100440";

    // The domain does not transport a warehouse, so the column keeps the empty warehouse code.
    private static final String WAREHOUSE_CODE = "";

    // The quantity of the domain keeps three decimals, like the quantity of the line.
    private static final int QUANTITY_SCALE = 3;

    private SalesNoteLineItemMapper() {
    }

    public static void toEntity(SalesNoteLineEntity entity, SalesNoteLine line) {
        SalesNoteLineEntityItem target = entity.getItem();
        target.setCodart(articleCode(line));
        target.setDesmod(MappingUtils.truncate(description(line), SalesNoteDefaults.DESMOD_MAX));
        target.setComentar(intrastatCode(line));
        target.setCanped(quantity(line));
        target.setCanser(quantity(line));
        target.setCodalm(WAREHOUSE_CODE);
    }

    public static ProductSku toDomainSku(SalesNoteLineEntity entity) {
        String code = MappingUtils.nullIfBlank(entity.getItem().getCodart());
        return code == null ? null : new ProductSku(code);
    }

    public static LineDescription toDomainDescription(SalesNoteLineEntity entity) {
        String description = MappingUtils.nullIfBlank(entity.getItem().getDesmod());
        return description == null ? null : new LineDescription(description);
    }

    public static Quantity toDomainQuantity(SalesNoteLineEntity entity) {
        BigDecimal quantity = entity.getItem().getCanped();
        return quantity == null ? null : new Quantity(quantity.setScale(QUANTITY_SCALE, RoundingMode.HALF_UP));
    }

    // The intrastat code travels as free text in COMENTAR, so the read path uses the lenient
    // factory of the domain: an unusable text is "absent", never an exception (ADR-007).
    public static Optional<IntrastatCode> toDomainIntrastatCode(SalesNoteLineEntity entity) {
        return IntrastatCode.find(entity.getItem().getComentar());
    }

    private static String articleCode(SalesNoteLine line) {
        if (line == null || line.sku() == null || line.sku().value() == null) {
            return ARTICLE_CODE_FALLBACK;
        }
        String code = line.sku().value();
        return code.isBlank() ? ARTICLE_CODE_FALLBACK : code;
    }

    private static String description(SalesNoteLine line) {
        if (line == null || line.description() == null || line.description().value() == null) {
            return "";
        }
        return line.description().value();
    }

    private static String intrastatCode(SalesNoteLine line) {
        if (line == null || line.intrastatCode() == null || line.intrastatCode().isEmpty()) {
            return "";
        }
        IntrastatCode code = line.intrastatCode().get();
        return code.value() == null ? "" : code.value();
    }

    private static BigDecimal quantity(SalesNoteLine line) {
        if (line == null || line.quantity() == null || line.quantity().value() == null) {
            return BigDecimal.ZERO;
        }
        return line.quantity().value();
    }
}
