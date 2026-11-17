package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.domain.entities.SalesNoteLine;
import com.digalco.erp.sales.note.domain.valueobjects.DocumentCurrency;
import com.digalco.erp.sales.note.domain.valueobjects.SalesNoteId;
import com.digalco.erp.sales.note.domain.valueobjects.Withholding;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityForeignCurrency;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityTaxConfiguration;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityTotals;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.audit.SalesNoteAuditMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.billing.SalesNoteBillingMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.commercial.SalesNoteCommercialConditionsMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.currency.SalesNoteForeignCurrencyMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.dates.SalesNoteDatesMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.identification.SalesNoteIdentificationMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.references.SalesNoteReferencesMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.shipping.SalesNoteShippingMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.tax.SalesNoteTaxConfigurationMapper;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.totals.SalesNoteTotalsMapper;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.application.projection.PostalCodeProjection;

import java.util.List;

public final class SalesNoteEntityMapper {

    private SalesNoteEntityMapper() {
    }

    public static SalesNoteEntity toEntity(SalesNote note, long idVenta) {
        return toEntity(note, "", idVenta);
    }

    public static SalesNoteEntity toEntity(SalesNote note, String forpagCode, long idVenta) {
        return toEntity(note, forpagCode, null, idVenta);
    }

    // The delivery postal code travels to the persistence layer as its catalogue projection: the
    // code of the projection is the postal code column of the header.
    private static SalesNoteEntity toEntity(SalesNote note,
                                            String forpagCode,
                                            PostalCodeProjection postalCode,
                                            long idVenta) {
        SalesNoteEntity entity = new SalesNoteEntity();
        SalesNoteIdentificationMapper.toEntity(entity, note);
        SalesNoteBillingMapper.toEntity(entity);
        SalesNoteAuditMapper.toEntity(entity, note, idVenta);
        SalesNoteDatesMapper.toEntity(entity, note);
        SalesNoteCommercialConditionsMapper.toEntity(entity, note, forpagCode);
        SalesNoteShippingMapper.toEntity(entity, note, postalCode);
        SalesNoteReferencesMapper.toEntity(entity, note);
        SalesNoteTaxConfigurationMapper.toEntity(entity, note);
        SalesNoteTotalsMapper.toEntity(entity, note);
        SalesNoteForeignCurrencyMapper.toEntity(entity, note);
        return entity;
    }

    // The payment method travels to the persistence layer as its catalogue projection: the code
    // of the projection is the forpag column, and the description rehydrates the domain name.
    public static SalesNoteEntity toEntity(SalesNote note,
                                           PaymentMethodProjection paymentMethodProjection,
                                           long idVenta) {
        String forpagCode = paymentMethodProjection == null ? "" : paymentMethodProjection.paymentMethodCode();
        return toEntity(note, forpagCode == null ? "" : forpagCode, idVenta);
    }

    public static SalesNoteEntity toEntity(SalesNote note,
                                           PaymentMethodProjection paymentMethodProjection,
                                           PostalCodeProjection postalCode,
                                           long idVenta) {
        String forpagCode = paymentMethodProjection == null ? "" : paymentMethodProjection.paymentMethodCode();
        return toEntity(note, forpagCode == null ? "" : forpagCode, postalCode, idVenta);
    }

    // The update mutates the header that already exists in the database: the natural key, the
    // invoice state and the internal sale identifier belong to the persisted row, so they are
    // never written here (ADR-025, ADR-026).
    public static void updateEntity(SalesNoteEntity target, SalesNote note) {
        updateEntity(target, note, "");
    }

    public static void updateEntity(SalesNoteEntity target, SalesNote note, String forpagCode) {
        updateEntity(target, note, forpagCode, null);
    }

    private static void updateEntity(SalesNoteEntity target,
                                     SalesNote note,
                                     String forpagCode,
                                     PostalCodeProjection postalCode) {
        SalesNoteAuditMapper.updateEntity(target, note);
        SalesNoteDatesMapper.updateEntity(target, note);
        SalesNoteCommercialConditionsMapper.updateEntity(target, note, forpagCode);
        SalesNoteShippingMapper.updateEntity(target, note, postalCode);
        SalesNoteReferencesMapper.updateEntity(target, note);
        SalesNoteTaxConfigurationMapper.updateEntity(target, note);
        SalesNoteTotalsMapper.updateEntity(target, note);
        SalesNoteForeignCurrencyMapper.updateEntity(target, note);
    }

    // The payment method travels to the persistence layer as its catalogue projection: the code
    // of the projection is the forpag column, and an absent projection preserves the code that
    // the row already carries.
    public static void updateEntity(SalesNoteEntity target,
                                    SalesNote note,
                                    PaymentMethodProjection paymentMethodProjection) {
        String forpagCode = paymentMethodProjection == null ? null : paymentMethodProjection.paymentMethodCode();
        updateEntity(target, note, forpagCode);
    }

    public static void updateEntity(SalesNoteEntity target,
                                    SalesNote note,
                                    PaymentMethodProjection paymentMethodProjection,
                                    PostalCodeProjection postalCode) {
        String forpagCode = paymentMethodProjection == null ? null : paymentMethodProjection.paymentMethodCode();
        updateEntity(target, note, forpagCode, postalCode);
    }

    public static SalesNote toDomain(SalesNoteEntity entity) {
        return toDomain(entity, null);
    }

    public static SalesNote toDomain(SalesNoteEntity entity, PaymentMethodProjection paymentMethodProjection) {
        if (entity == null) {
            return null;
        }
        // SRP discipline: the root is the only place that crosses the embeddable boundary. The
        // currency is resolved once here and handed down to the sub-mappers that need to know
        // whether the amounts of the header are base currency amounts or document amounts.
        DocumentCurrency currency = SalesNoteTaxConfigurationMapper.toDomainCurrency(entity);
        SalesNoteEntityTaxConfiguration taxConfiguration = entity.getTaxConfiguration();
        SalesNoteEntityTotals totals = entity.getTotals();
        SalesNoteEntityForeignCurrency foreignCurrency = entity.getForeignCurrency();
        Withholding withholding = SalesNoteTotalsMapper.toDomainWithholding(totals, foreignCurrency,
                currency.currency());
        return new SalesNote(
                // The read path uses the bypass constructor of the identity: a stored row may
                // carry an exercise or a number outside the validated range (ADR-007).
                new SalesNoteId(SalesNoteIdentificationMapper.toDomainExercise(entity),
                        SalesNoteIdentificationMapper.toDomainNumber(entity)),
                SalesNoteIdentificationMapper.toDomainSeries(entity),
                SalesNoteDatesMapper.toDomain(entity),
                SalesNoteReferencesMapper.toDomain(entity),
                SalesNoteIdentificationMapper.toDomainCustomer(entity),
                // The header stores the commercial agent in CODREP: absent, NONE or unknown codes
                // rehydrate as the absence of an agent.
                SalesNoteCommercialConditionsMapper.toDomainCommercialAgent(entity),
                SalesNoteCommercialConditionsMapper.toDomain(entity, paymentMethodProjection),
                SalesNoteCommercialConditionsMapper.toDomainBillingType(entity),
                SalesNoteTaxConfigurationMapper.toDomain(taxConfiguration, withholding),
                SalesNoteTotalsMapper.toDomain(totals, foreignCurrency, taxConfiguration, currency.currency(),
                        withholding),
                SalesNoteShippingMapper.toDomain(entity.getShipping(), foreignCurrency, currency.currency()),
                SalesNoteReferencesMapper.toDomainObservations(entity),
                currency,
                // The lines are rehydrated one by one and composed by the gateway, not here.
                List.of());
    }

    // The header is rehydrated without its lines and the lines are rehydrated from their own rows:
    // the composition is the gateway's job, and the bypass constructor is the ADR-007 path for a
    // relaxed snapshot that may not satisfy the validating factory.
    public static SalesNote withLines(SalesNote header, List<SalesNoteLine> lines) {
        return new SalesNote(
                header.id(),
                header.series(),
                header.dates(),
                header.references(),
                header.customer(),
                header.commercialAgent(),
                header.paymentMethod(),
                header.billingType(),
                header.taxConfiguration(),
                header.totals(),
                header.shippingDetails(),
                header.observations(),
                header.currency(),
                lines);
    }
}
