package com.digalco.erp.purchase.note.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.purchase.note.domain.model.PurchaseNote;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.adapter.WingestPurchaseNotePaymentDaysValidator;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntity;
import com.digalco.erp.purchase.note.infrastructure.erp.wingest.entity.PurchaseNoteEntityCommercialConditions;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.payment.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;
import com.digalco.erp.shared.infrastructure.erp.wingest.commercial.AgentColumnTranslator;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.mapper.PaymentConditionsColumnTranslator;

import java.util.Optional;

public final class PurchaseNoteCommercialConditionsMapper {

    private PurchaseNoteCommercialConditionsMapper() {
    }

    public static void toEntity(PurchaseNoteEntity entity, PurchaseNote note, String forpagCode) {
        writeConditions(entity, note);
        entity.getCommercialConditions().setForpag(forpagCode == null ? "" : forpagCode);
    }

    // The payment method code is resolved by the caller from the catalogue: when the caller
    // resolves none, the code already stored in the row is preserved, because an unresolved
    // code is not a request to erase a resolved one (ADR-028).
    public static void updateEntity(PurchaseNoteEntity entity, PurchaseNote note, String forpagCode) {
        writeConditions(entity, note);
        if (forpagCode == null || forpagCode.isBlank()) {
            return;
        }
        entity.getCommercialConditions().setForpag(forpagCode);
    }

    private static void writeConditions(PurchaseNoteEntity entity, PurchaseNote note) {
        // The day columns hold at most two days, so the extra days must be a business error
        // (422) and never reach the shared translator backstop (server error).
        WingestPurchaseNotePaymentDaysValidator.validate(note);
        PurchaseNoteEntityCommercialConditions target = entity.getCommercialConditions();
        PaymentMethod paymentMethod = note.paymentMethod();
        int numberOfPayments = PaymentConditionsColumnTranslator.numberOfPaymentsColumn(paymentMethod);
        int intervalDays = PaymentConditionsColumnTranslator.intervalColumn(paymentMethod);
        target.setNumven(numberOfPayments);
        target.setPriven(intervalDays);
        target.setEntven(PaymentConditionsColumnTranslator.entryIntervalColumn(numberOfPayments, intervalDays));
        target.setDiapag1(PaymentConditionsColumnTranslator.firstPaymentDayColumn(paymentMethod));
        target.setDiapag2(PaymentConditionsColumnTranslator.secondPaymentDayColumn(paymentMethod));
        target.setCodrep(AgentColumnTranslator.toColumn(note.commercialAgent().orElse(null)));
    }

    // The domain name of the payment method is the catalogue description, never the technical
    // forpag code: the code is an identity, the description is the business text (ADR-028).
    public static PaymentMethod toDomain(PurchaseNoteEntity entity, PaymentMethodProjection paymentMethodProjection) {
        PurchaseNoteEntityCommercialConditions conditions = entity.getCommercialConditions();
        String description = paymentMethodProjection == null ? null : paymentMethodProjection.description();
        Integer intervalDays = PaymentConditionsColumnTranslator.intervalDaysColumn(conditions.getPriven());
        Integer numberOfPayments = PaymentConditionsColumnTranslator.numberOfPaymentsColumn(conditions.getNumven());
        return new PaymentMethod(
                MappingUtils.valueObjectOrNull(description, PaymentMethodName::create),
                PaymentConditionsColumnTranslator.paymentDays(conditions.getDiapag1(), conditions.getDiapag2()),
                // ADR-007 bypass: the interval and the count come from already persisted columns,
                // so a legacy value outside 1..999 is rehydrated verbatim — the read never throws.
                intervalDays == null ? null : new PaymentIntervalDays(intervalDays),
                numberOfPayments == null ? null : new NumberOfPayments(numberOfPayments));
    }

    // The header stores the commercial agent in CODREP: absent, NONE or unknown codes rehydrate
    // as the absence of an agent.
    public static Optional<AgentName> toDomainCommercialAgent(PurchaseNoteEntity entity) {
        return AgentColumnTranslator.toDomain(entity.getCommercialConditions().getCodrep());
    }
}
