package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper;

import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.note.domain.model.vo.LineTaxInfo;
import com.digalco.erp.purchase.note.domain.model.vo.SerialNumber;
import com.digalco.erp.purchase.note.domain.model.vo.TaxConfiguration;
import com.digalco.erp.purchase.note.domain.model.vo.Weight;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteLineEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.line.PurchaseNoteLineIdentificationMapper;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.line.PurchaseNoteLineItemMapper;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.line.PurchaseNoteLineLogisticsMapper;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.line.PurchaseNoteLinePricingMapper;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.line.PurchaseNoteLineTraceabilityMapper;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.line.LineDescription;
import com.digalco.erp.shared.domain.valueobjects.line.LineNumber;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.quantity.Quantity;
import com.digalco.erp.shared.domain.valueobjects.temporal.WarrantyDays;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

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
        PurchaseNoteLinePricingMapper.toEntity(entity, line, note);
        PurchaseNoteLineLogisticsMapper.toEntity(entity, line, note);
        PurchaseNoteLineTraceabilityMapper.toEntity(entity, line, note);
        return entity;
    }

    // The line table does not carry the currency of the document, so the caller that owns the
    // header passes it: without it the amounts are read as base currency amounts. The exchange
    // rate is needed as well, because the columns without the "div" suffix hold the amounts of
    // the base currency (ADR-063 D8) and they have to be converted back to the document currency.
    // The header also holds the VAT rates of the lines: the line table carries only the VAT
    // category, so without the tax configuration of the header the line is rehydrated with the
    // zero rate.
    public static PurchaseNoteLine toDomain(PurchaseNoteLineEntity entity, Currency documentCurrency,
                                             BigDecimal exchangeRate, TaxConfiguration taxConfiguration) {
        if (entity == null) {
            return null;
        }
        Currency currency = documentCurrency == null ? Currency.EUR : documentCurrency;
        ProductSku sku = PurchaseNoteLineItemMapper.toDomainSku(entity);
        LineDescription description = PurchaseNoteLineItemMapper.toDomainDescription(entity);
        Weight weight = PurchaseNoteLineLogisticsMapper.toDomainWeight(entity);
        Quantity quantity = PurchaseNoteLineItemMapper.toDomainQuantity(entity);
        LineTaxInfo taxInfo = PurchaseNoteLinePricingMapper.toDomainTaxInfo(entity, taxConfiguration);
        List<SerialNumber> serialNumbers = PurchaseNoteLineTraceabilityMapper.toDomainSerialNumbers(entity);
        // The read path uses the bypass constructors: a legacy row must never fail the
        // rehydration (ADR-007).
        return new PurchaseNoteLine(
                new LineNumber(entity.getIdentification().getNumlin()),
                sku,
                description,
                weight,
                quantity,
                // The warranty is not persisted by the purchase header, so it is absent.
                WarrantyDays.create(WarrantyDays.NO_WARRANTY),
                PurchaseNoteLinePricingMapper.toDomainPricing(entity, currency, exchangeRate),
                taxInfo,
                serialNumbers,
                // The batch allocations have no column in albfaclp: they stay in the domain only,
                // exactly like in sales.
                List.of());
    }

    public static List<PurchaseNoteLine> toDomain(List<PurchaseNoteLineEntity> entities, Currency documentCurrency,
                                                   BigDecimal exchangeRate, TaxConfiguration taxConfiguration) {
        if (entities == null || entities.isEmpty()) {
            return List.of();
        }
        List<PurchaseNoteLine> lines = new ArrayList<>(entities.size());
        for (PurchaseNoteLineEntity entity : entities) {
            lines.add(toDomain(entity, documentCurrency, exchangeRate, taxConfiguration));
        }
        return lines;
    }
}
