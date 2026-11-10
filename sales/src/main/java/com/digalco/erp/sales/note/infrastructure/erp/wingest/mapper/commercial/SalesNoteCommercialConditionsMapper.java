package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.adapter.WingestSalesNotePaymentDaysValidator;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityCommercialConditions;
import com.digalco.erp.shared.application.projection.PaymentMethodProjection;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.payment.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;
import com.digalco.erp.shared.infrastructure.erp.wingest.commercial.AgentColumnTranslator;
import com.digalco.erp.shared.infrastructure.erp.wingest.commercial.BillingTypeColumnTranslator;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.mapper.PaymentConditionsColumnTranslator;

import java.util.Optional;

public final class SalesNoteCommercialConditionsMapper {

    private SalesNoteCommercialConditionsMapper() {
    }

    public static void toEntity(SalesNoteEntity entity, SalesNote note, String forpagCode) {
        writeConditions(entity, note);
        entity.getCommercialConditions().setForpag(forpagCode == null ? "" : forpagCode);
    }

    // The payment method code is resolved by the caller from the catalogue: when the caller
    // resolves none, the code already stored in the row is preserved, because an unresolved
    // code is not a request to erase a resolved one (ADR-028).
    public static void updateEntity(SalesNoteEntity entity, SalesNote note, String forpagCode) {
        writeConditions(entity, note);
        if (forpagCode == null || forpagCode.isBlank()) {
            return;
        }
        entity.getCommercialConditions().setForpag(forpagCode);
    }

    private static void writeConditions(SalesNoteEntity entity, SalesNote note) {
        // The day columns hold at most two days, so the extra days must be a business error
        // (422) and never reach the shared translator backstop (server error).
        WingestSalesNotePaymentDaysValidator.validate(note);
        SalesNoteEntityCommercialConditions target = entity.getCommercialConditions();
        BillingType billingType = note.billingType();
        target.setTipfac(billingType == null ? "" : BillingTypeColumnTranslator.toColumn(billingType));

        PaymentMethod paymentMethod = note.paymentMethod();
        int numberOfPayments = PaymentConditionsColumnTranslator.numberOfPaymentsColumn(paymentMethod);
        int intervalDays = PaymentConditionsColumnTranslator.intervalColumn(paymentMethod);
        target.setNumpag(numberOfPayments);
        target.setPripag(intervalDays);
        target.setEntpag(PaymentConditionsColumnTranslator.entryIntervalColumn(numberOfPayments, intervalDays));
        target.setDiapag1(PaymentConditionsColumnTranslator.firstPaymentDayColumn(paymentMethod));
        target.setDiapag2(PaymentConditionsColumnTranslator.secondPaymentDayColumn(paymentMethod));

        // The domain does not transport a customer tariff.
        target.setTarcli(0);
        target.setCodrep(AgentColumnTranslator.toColumn(note.commercialAgent().orElse(null)));
    }

    // The domain name of the payment method is the catalogue description, never the technical
    // forpag code: the code is an identity, the description is the business text.
    public static PaymentMethod toDomain(SalesNoteEntity entity, PaymentMethodProjection paymentMethodProjection) {
        SalesNoteEntityCommercialConditions conditions = entity.getCommercialConditions();
        String description = paymentMethodProjection == null ? null : paymentMethodProjection.description();
        Integer intervalDays = PaymentConditionsColumnTranslator.intervalDaysColumn(conditions.getPripag());
        Integer numberOfPayments = PaymentConditionsColumnTranslator.numberOfPaymentsColumn(conditions.getNumpag());
        return new PaymentMethod(
                MappingUtils.valueObjectOrNull(description, PaymentMethodName::create),
                PaymentConditionsColumnTranslator.paymentDays(conditions.getDiapag1(), conditions.getDiapag2()),
                // ADR-007 bypass: the interval and the count come from already persisted columns,
                // so a legacy value outside 1..999 is rehydrated verbatim — the read never throws.
                intervalDays == null ? null : new PaymentIntervalDays(intervalDays),
                numberOfPayments == null ? null : new NumberOfPayments(numberOfPayments));
    }

    public static BillingType toDomainBillingType(SalesNoteEntity entity) {
        return BillingTypeColumnTranslator.toDomain(entity.getCommercialConditions().getTipfac());
    }

    public static Optional<AgentName> toDomainCommercialAgent(SalesNoteEntity entity) {
        return AgentColumnTranslator.toDomain(entity.getCommercialConditions().getCodrep());
    }
}
