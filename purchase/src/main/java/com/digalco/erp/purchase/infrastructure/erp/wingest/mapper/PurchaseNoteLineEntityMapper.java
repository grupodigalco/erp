package com.digalco.erp.purchase.infrastructure.erp.wingest.mapper;

import com.digalco.erp.purchase.domain.model.PurchaseNote;
import com.digalco.erp.purchase.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.domain.model.vo.MonetaryAmount;
import com.digalco.erp.purchase.domain.model.vo.Quantity;
import com.digalco.erp.purchase.infrastructure.erp.wingest.entity.PurchaseNoteLineEntity;
import com.digalco.erp.purchase.infrastructure.erp.wingest.entity.PurchaseNoteLineEntityIdentification;
import com.digalco.erp.purchase.infrastructure.erp.wingest.entity.PurchaseNoteLineEntityItem;
import com.digalco.erp.purchase.infrastructure.erp.wingest.entity.PurchaseNoteLineEntityPricing;
import com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.line.PurchaseNoteLineIdentificationMapper;
import com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.line.PurchaseNoteLineItemMapper;
import com.digalco.erp.purchase.infrastructure.erp.wingest.mapper.line.PurchaseNoteLinePricingMapper;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;

import java.math.BigDecimal;

public final class PurchaseNoteLineEntityMapper {

    private PurchaseNoteLineEntityMapper() {
    }

    // The header is the source of the denormalized columns of the line (the natural key). Taking
    // them from the same aggregate is what guarantees that the foreign key of the line always
    // matches the key of its header.
    public static PurchaseNoteLineEntity toEntity(PurchaseNoteLine line, PurchaseNote note, int idlinea) {
        PurchaseNoteLineEntity entity = new PurchaseNoteLineEntity();
        PurchaseNoteLineIdentificationMapper.toEntity(entity, line, note, idlinea);
        PurchaseNoteLineItemMapper.toEntity(entity, line);
        PurchaseNoteLinePricingMapper.toEntity(entity, line);
        return entity;
    }

    public static PurchaseNoteLine toDomain(PurchaseNoteLineEntity entity) {
        if (entity == null) {
            return null;
        }
        PurchaseNoteLineEntityIdentification identification = entity.getIdentification();
        PurchaseNoteLineEntityItem item = entity.getItem();
        PurchaseNoteLineEntityPricing pricing = entity.getPricing();
        // The read path uses the bypass constructors: a legacy row must never break the
        // rehydration because of an absent description or an absent amount (ADR-007).
        return new PurchaseNoteLine(
                identification == null || identification.getNumlin() == null ? 0 : identification.getNumlin(),
                item == null ? "" : MappingUtils.nz(item.getCodart()),
                new Quantity(amount(item == null ? null : item.getCanped())),
                new MonetaryAmount(amount(pricing == null ? null : pricing.getPre())),
                new MonetaryAmount(amount(pricing == null ? null : pricing.getSubtot())),
                item == null ? null : MappingUtils.nullIfBlank(item.getDesmod()));
    }

    private static BigDecimal amount(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }
}
