package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper;

import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.domain.model.PurchaseNoteLine;
import com.digalco.erp.purchase.note.domain.model.vo.DocumentCurrency;
import com.digalco.erp.purchase.note.domain.model.vo.PurchaseNoteId;
import com.digalco.erp.purchase.note.domain.model.vo.Withholding;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntityForeignCurrency;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntityTaxConfiguration;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntityTotals;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.audit.PurchaseNoteAuditMapper;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.billing.PurchaseNoteBillingMapper;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.commercial.PurchaseNoteCommercialConditionsMapper;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.currency.PurchaseNoteForeignCurrencyMapper;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.dates.PurchaseNoteDatesMapper;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.identification.PurchaseNoteIdentificationMapper;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.references.PurchaseNoteReferencesMapper;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.shipping.PurchaseNoteShippingMapper;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.tax.PurchaseNoteTaxConfigurationMapper;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.totals.PurchaseNoteTotalsMapper;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;

import java.util.List;

public final class PurchaseNoteEntityMapper {

    // The capacity of the FORPAG column, which mirrors @Column(length = 2) of the commercial
    // conditions of the purchase note.
    public static final int FORPAG_MAX = 2;

    private PurchaseNoteEntityMapper() {
    }

    // The payment method is a round-trip field: the code of the catalogue row travels printed on
    // the invoice the external ERP produces, so a code that exceeds the column capacity cannot be
    // truncated. The guard is explicit and not part of the projection because the audit builds its
    // expected side with the real writers: a throwing projection would break the audit instead of
    // reporting the discrepancy. The adapter invokes it before it writes anything.
    // The name of the payment method never reaches this guard: it is resolved into a code by the
    // catalogue before the write path starts.
    public static void requireForpagCapacity(String forpagCode) {
        if (forpagCode == null) {
            return;
        }
        int actual = forpagCode.length();
        if (actual > FORPAG_MAX) {
            throw new PurchaseNotePaymentMethodTooLongException(FORPAG_MAX, actual);
        }
    }

    public static PurchaseNoteEntity toEntity(PurchaseNote note, long idCompra, String forpagCode) {
        PurchaseNoteEntity entity = new PurchaseNoteEntity();
        PurchaseNoteIdentificationMapper.toEntity(entity, note);
        PurchaseNoteBillingMapper.toEntity(entity);
        PurchaseNoteAuditMapper.toEntity(entity, note, idCompra);
        PurchaseNoteDatesMapper.toEntity(entity, note);
        PurchaseNoteCommercialConditionsMapper.toEntity(entity, note, forpagCode);
        PurchaseNoteReferencesMapper.toEntity(entity, note);
        PurchaseNoteShippingMapper.toEntity(entity, note);
        PurchaseNoteTaxConfigurationMapper.toEntity(entity, note);
        PurchaseNoteTotalsMapper.toEntity(entity, note);
        PurchaseNoteForeignCurrencyMapper.toEntity(entity, note);
        return entity;
    }

    // The update mutates the header that already exists in the database: the natural key, the
    // invoice state and the internal purchase identifier belong to the persisted row, so they are
    // never written here (ADR-025, ADR-026).
    public static void updateEntity(PurchaseNoteEntity target, PurchaseNote note, String forpagCode) {
        PurchaseNoteAuditMapper.updateEntity(target, note);
        PurchaseNoteDatesMapper.updateEntity(target, note);
        PurchaseNoteCommercialConditionsMapper.updateEntity(target, note, forpagCode);
        PurchaseNoteReferencesMapper.updateEntity(target, note);
        PurchaseNoteShippingMapper.updateEntity(target, note);
        PurchaseNoteTaxConfigurationMapper.updateEntity(target, note);
        PurchaseNoteTotalsMapper.updateEntity(target, note);
        PurchaseNoteForeignCurrencyMapper.updateEntity(target, note);
    }

    public static PurchaseNote toDomain(PurchaseNoteEntity entity) {
        return toDomain(entity, null);
    }

    public static PurchaseNote toDomain(PurchaseNoteEntity entity, PaymentMethodProjection paymentMethodProjection) {
        if (entity == null) {
            return null;
        }
        // SRP discipline: the root is the only place that crosses the embeddable boundary. The
        // currency is resolved once here and handed down to the sub-mappers that need to know
        // whether the amounts of the header are base currency amounts or document amounts.
        DocumentCurrency currency = PurchaseNoteTaxConfigurationMapper.toDomainCurrency(entity);
        PurchaseNoteEntityTaxConfiguration taxConfiguration = entity.getTaxConfiguration();
        PurchaseNoteEntityTotals totals = entity.getTotals();
        PurchaseNoteEntityForeignCurrency foreignCurrency = entity.getForeignCurrency();
        Withholding withholding = PurchaseNoteTotalsMapper.toDomainWithholding(totals, foreignCurrency,
                currency.currency());
        return new PurchaseNote(
                // The read path uses the bypass constructor of the identity: a stored row may
                // carry an exercise or a number outside the validated range (ADR-007).
                new PurchaseNoteId(PurchaseNoteIdentificationMapper.toDomainExercise(entity),
                        PurchaseNoteIdentificationMapper.toDomainNumber(entity)),
                PurchaseNoteIdentificationMapper.toDomainSeries(entity),
                PurchaseNoteDatesMapper.toDomain(entity),
                PurchaseNoteReferencesMapper.toDomain(entity),
                PurchaseNoteIdentificationMapper.toDomainPurchaseProvider(entity),
                // The header stores the commercial agent in CODREP: absent, NONE or unknown codes
                // rehydrate as the absence of an agent.
                PurchaseNoteCommercialConditionsMapper.toDomainCommercialAgent(entity),
                PurchaseNoteCommercialConditionsMapper.toDomain(entity, paymentMethodProjection),
                // albfaccp has no column for the periodicity of the billing (TIPFAC), so the
                // rehydration keeps it absent: it is a documented divergence of the read path.
                null,
                PurchaseNoteTaxConfigurationMapper.toDomain(taxConfiguration, withholding),
                PurchaseNoteTotalsMapper.toDomain(totals, foreignCurrency, taxConfiguration, currency.currency(),
                        withholding),
                PurchaseNoteShippingMapper.toDomain(entity.getShipping(), foreignCurrency, currency.currency()),
                PurchaseNoteReferencesMapper.toDomainObservations(entity),
                currency,
                // The lines are rehydrated one by one and composed by the gateway, not here.
                List.of());
    }

    // The header is rehydrated without its lines and the lines are rehydrated from their own rows:
    // the composition is the gateway's job, and the bypass constructor is the ADR-007 path for a
    // relaxed snapshot that may not satisfy the validating factory.
    public static PurchaseNote withLines(PurchaseNote header, List<PurchaseNoteLine> lines) {
        return new PurchaseNote(
                header.id(),
                header.series(),
                header.dates(),
                header.references(),
                header.provider(),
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
