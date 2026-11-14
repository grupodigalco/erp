package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.line;

import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.shared.domain.valueobjects.line.LineDescription;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import com.digalco.erp.sales.note.domain.valueobjects.LineRole;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntityItem;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.SalesNoteDefaults;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.metadata.LineCommentCodec;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.metadata.LineCommentPayload;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.metadata.LineHierarchyMetadata;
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
        target.setComentar(LineCommentCodec.encode(toPayload(line)));
        target.setCanped(quantity(line));
        target.setCanser(quantity(line));
        target.setCodalm(WAREHOUSE_CODE);
    }

    public static ProductSku toDomainSku(SalesNoteLineEntity entity) {
        SalesNoteLineEntityItem item = item(entity);
        if (item == null) {
            return null;
        }
        String code = MappingUtils.nullIfBlank(item.getCodart());
        return code == null ? null : new ProductSku(code);
    }

    public static LineDescription toDomainDescription(SalesNoteLineEntity entity) {
        SalesNoteLineEntityItem item = item(entity);
        if (item == null) {
            return null;
        }
        String description = MappingUtils.nullIfBlank(item.getDesmod());
        return description == null ? null : new LineDescription(description);
    }

    public static Quantity toDomainQuantity(SalesNoteLineEntity entity) {
        SalesNoteLineEntityItem item = item(entity);
        if (item == null) {
            return null;
        }
        BigDecimal quantity = item.getCanped();
        return quantity == null ? null : new Quantity(quantity.setScale(QUANTITY_SCALE, RoundingMode.HALF_UP));
    }

    // COMENTAR carries the envelope of the line: the hierarchy travels in it, so the read path
    // decodes the column once.
    public static Optional<LineCommentPayload> toDomainPayload(SalesNoteLineEntity entity) {
        SalesNoteLineEntityItem item = item(entity);
        return item == null ? Optional.empty() : LineCommentCodec.decode(item.getComentar());
    }

    public static LineHierarchyMetadata toDomainHierarchyMetadata(Optional<LineCommentPayload> payload) {
        if (payload == null || payload.isEmpty()) {
            return LineHierarchyMetadata.standalone();
        }
        LineHierarchyMetadata metadata = payload.get().hierarchy();
        if (metadata == null) {
            return LineHierarchyMetadata.standalone();
        }
        return metadata;
    }

    // The read path never throws: a line without its item group is a line without an article, a
    // description, a heading and a quantity, so every value is simply absent.
    private static SalesNoteLineEntityItem item(SalesNoteLineEntity entity) {
        return entity == null ? null : entity.getItem();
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

    // The line can come from the bypass path of ADR-007, so every sub object is treated as
    // optional. The write path applies the same coherence rules as the read path, so the bridge
    // never persists a hierarchy it would refuse to rehydrate.
    private static LineCommentPayload toPayload(SalesNoteLine line) {
        LineRole role = line == null ? null : line.role();
        Integer parentLineNumber = null;
        Optional<LineNumber> parent = line == null ? null : line.parentLineNumber();
        if (parent != null && parent.isPresent() && parent.get() != null) {
            parentLineNumber = parent.get().value();
        }
        boolean isMainComponent = line != null && line.isMainComponent();
        LineNumber ownLineNumber = line == null ? null : line.lineNumber();
        Integer lineNumber = ownLineNumber == null ? null : ownLineNumber.value();
        LineHierarchyMetadata metadata = LineHierarchyMetadata.coherent(
                new LineHierarchyMetadata(role, parentLineNumber, isMainComponent), lineNumber);
        return new LineCommentPayload(metadata);
    }

    private static BigDecimal quantity(SalesNoteLine line) {
        if (line == null || line.quantity() == null || line.quantity().value() == null) {
            return BigDecimal.ZERO;
        }
        return line.quantity().value();
    }
}
