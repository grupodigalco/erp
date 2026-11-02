package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.sales.note.domain.valueobjects.LineCommercialPricing;
import com.digalco.erp.sales.note.domain.valueobjects.LineDescription;
import com.digalco.erp.sales.note.domain.valueobjects.LineHierarchy;
import com.digalco.erp.sales.note.domain.valueobjects.LineTaxInfo;
import com.digalco.erp.sales.note.domain.valueobjects.Quantity;
import com.digalco.erp.sales.note.domain.valueobjects.SerialNumber;
import com.digalco.erp.sales.note.domain.valueobjects.TaxConfiguration;
import com.digalco.erp.sales.note.domain.valueobjects.WarrantyCoverage;
import com.digalco.erp.sales.note.domain.valueobjects.Weight;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteLineEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.line.SalesNoteLineHeaderDataMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.line.SalesNoteLineIdentificationMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.line.SalesNoteLineItemMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.line.SalesNoteLineLogisticsMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.line.SalesNoteLinePricingMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.line.SalesNoteLineTraceabilityMapper;
import com.digalco.erp.shared.domain.valueobjects.fiscal.IntrastatCode;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public final class SalesNoteLineEntityMapper {

    private SalesNoteLineEntityMapper() {
    }

    // The header is the source of the denormalized columns of the line (the natural key, the
    // customer code, the customer order reference and the dates). Taking them from the same
    // aggregate is what guarantees that the foreign key of the line always matches the key of
    // its header.
    public static SalesNoteLineEntity toEntity(SalesNoteLine line, SalesNote note, int idlinea) {
        SalesNoteLineEntity entity = new SalesNoteLineEntity();
        SalesNoteLineIdentificationMapper.toEntity(entity, line, note, idlinea);
        SalesNoteLineHeaderDataMapper.toEntity(entity, line, note);
        SalesNoteLineItemMapper.toEntity(entity, line);
        SalesNoteLinePricingMapper.toEntity(entity, line, note);
        SalesNoteLineLogisticsMapper.toEntity(entity, line, note);
        SalesNoteLineTraceabilityMapper.toEntity(entity, line, note);
        return entity;
    }

    public static SalesNoteLine toDomain(SalesNoteLineEntity entity) {
        return toDomain(entity, Currency.EUR, BigDecimal.ONE, null);
    }

    // The line table does not carry the currency of the document, so the caller that owns the
    // header passes it: without it the amounts are read as base currency amounts. The exchange
    // rate is needed as well, because the columns without the "div" suffix hold the amounts of
    // the base currency (D8) and they have to be converted back to the document currency.
    // Without an exchange rate no conversion is possible, so the amounts stored in the base
    // currency columns are read as they are. The header also holds the VAT rates of the lines:
    // the line table carries only the VAT category, so without the tax configuration of the
    // header the line is rehydrated with the zero rate.
    public static SalesNoteLine toDomain(SalesNoteLineEntity entity, Currency documentCurrency) {
        return toDomain(entity, documentCurrency, BigDecimal.ONE, null);
    }

    public static SalesNoteLine toDomain(SalesNoteLineEntity entity, Currency documentCurrency,
                                         BigDecimal exchangeRate) {
        return toDomain(entity, documentCurrency, exchangeRate, null);
    }

    public static SalesNoteLine toDomain(SalesNoteLineEntity entity, Currency documentCurrency,
                                         BigDecimal exchangeRate, TaxConfiguration taxConfiguration) {
        if (entity == null) {
            return null;
        }
        Currency currency = documentCurrency == null ? Currency.EUR : documentCurrency;
        LineHierarchy hierarchy = SalesNoteLineIdentificationMapper.toDomainHierarchy(entity);
        ProductSku sku = SalesNoteLineItemMapper.toDomainSku(entity);
        LineDescription description = SalesNoteLineItemMapper.toDomainDescription(entity);
        Weight weight = SalesNoteLineLogisticsMapper.toDomainWeight(entity);
        Optional<IntrastatCode> intrastatCode = SalesNoteLineItemMapper.toDomainIntrastatCode(entity);
        Quantity quantity = SalesNoteLineItemMapper.toDomainQuantity(entity);
        WarrantyCoverage warranty = SalesNoteLineLogisticsMapper.toDomainWarranty(entity);
        LineCommercialPricing pricing = SalesNoteLinePricingMapper.toDomainPricing(entity, currency,
                exchangeRate);
        LineTaxInfo taxInfo = SalesNoteLinePricingMapper.toDomainTaxInfo(entity, taxConfiguration);
        List<SerialNumber> serialNumbers = SalesNoteLineTraceabilityMapper.toDomainSerialNumbers(entity);
        // The batch allocations are not part of the line table, so they stay absent.
        return new SalesNoteLine(hierarchy, sku, description, weight, intrastatCode, quantity, warranty,
                pricing, taxInfo, serialNumbers, List.of());
    }
}
