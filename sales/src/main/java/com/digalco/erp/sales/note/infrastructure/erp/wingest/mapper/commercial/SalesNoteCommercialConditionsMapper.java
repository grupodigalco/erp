package com.digalco.erp.sales.note.infrastructure.erp.wingest.mapper.commercial;

import com.digalco.erp.sales.note.domain.entities.SalesNote;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntity;
import com.digalco.erp.sales.note.infrastructure.erp.wingest.entity.SalesNoteEntityCommercialConditions;
import com.digalco.erp.shared.domain.valueobjects.name.AgentName;
import com.digalco.erp.shared.domain.valueobjects.payment.BillingType;
import com.digalco.erp.shared.domain.valueobjects.payment.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDay;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;
import com.digalco.erp.shared.infrastructure.erp.wingest.commercial.AgentColumnTranslator;
import com.digalco.erp.shared.infrastructure.erp.wingest.commercial.BillingTypeColumnTranslator;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class SalesNoteCommercialConditionsMapper {

    private SalesNoteCommercialConditionsMapper() {
    }

    public static void toEntity(SalesNoteEntity entity, SalesNote note, String forpagCode) {
        SalesNoteEntityCommercialConditions target = entity.getCommercialConditions();
        target.setForpag(forpagCode == null ? "" : forpagCode);
        BillingType billingType = note.billingType();
        target.setTipfac(billingType == null ? "" : BillingTypeColumnTranslator.toColumn(billingType));

        PaymentMethod paymentMethod = note.paymentMethod();
        int numberOfPayments = numberOfPayments(paymentMethod);
        int intervalDays = intervalDays(paymentMethod);
        target.setNumpag(numberOfPayments);
        target.setPripag(intervalDays);
        // The interval only paces a payment plan: a single payment has no interval.
        target.setEntpag(numberOfPayments > 1 ? intervalDays : 0);
        target.setDiapag1(paymentDay(paymentMethod, 0));
        target.setDiapag2(paymentDay(paymentMethod, 1));

        // The domain does not transport a customer tariff.
        target.setTarcli(0);
        target.setCodrep(AgentColumnTranslator.toColumn(note.commercialAgent().orElse(null)));
    }

    public static PaymentMethod toDomain(SalesNoteEntity entity) {
        SalesNoteEntityCommercialConditions conditions = entity.getCommercialConditions();
        return new PaymentMethod(
                PaymentMethodName.create(MappingUtils.nullIfBlank(conditions.getForpag())),
                toDomainPaymentDays(conditions),
                conditions.getPripag() != null && conditions.getPripag() != 0
                        ? PaymentIntervalDays.create(conditions.getPripag()) : null,
                conditions.getNumpag() != null && conditions.getNumpag() != 0
                        ? NumberOfPayments.create(conditions.getNumpag()) : null);
    }

    public static BillingType toDomainBillingType(SalesNoteEntity entity) {
        return BillingTypeColumnTranslator.toDomain(entity.getCommercialConditions().getTipfac());
    }

    public static Optional<AgentName> toDomainCommercialAgent(SalesNoteEntity entity) {
        return AgentColumnTranslator.toDomain(entity.getCommercialConditions().getCodrep());
    }

    private static int numberOfPayments(PaymentMethod paymentMethod) {
        if (paymentMethod == null || paymentMethod.numberOfPayments() == null) {
            return 0;
        }
        return paymentMethod.numberOfPayments().value();
    }

    private static int intervalDays(PaymentMethod paymentMethod) {
        if (paymentMethod == null || paymentMethod.intervalDays() == null) {
            return 0;
        }
        return paymentMethod.intervalDays().value();
    }

    // The column pair holds at most two payment days: the guard against more than two days is
    // the responsibility of the adapter.
    private static int paymentDay(PaymentMethod paymentMethod, int index) {
        if (paymentMethod == null || paymentMethod.paymentDays() == null) {
            return 0;
        }
        List<PaymentDay> days = paymentMethod.paymentDays().values();
        if (index >= days.size()) {
            return 0;
        }
        PaymentDay day = days.get(index);
        return day == null ? 0 : day.value();
    }

    private static PaymentDays toDomainPaymentDays(SalesNoteEntityCommercialConditions conditions) {
        List<Integer> days = new ArrayList<>(2);
        if (conditions.getDiapag1() != null && conditions.getDiapag1() != 0) {
            days.add(conditions.getDiapag1());
        }
        if (conditions.getDiapag2() != null && conditions.getDiapag2() != 0) {
            days.add(conditions.getDiapag2());
        }
        if (days.isEmpty()) {
            return null;
        }
        return PaymentDays.of(days);
    }
}
