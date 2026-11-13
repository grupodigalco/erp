package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.payment;

import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntity;
import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntityPaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.money.Currency;
import com.digalco.erp.shared.domain.valueobjects.payment.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;
import com.digalco.erp.shared.infrastructure.erp.mapping.MappingUtils;
import com.digalco.erp.shared.infrastructure.erp.wingest.currency.CurrencyColumnCodes;
import com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.mapper.PaymentConditionsColumnTranslator;

public final class ProviderPaymentMethodMapper {

    private ProviderPaymentMethodMapper() {
    }

    public static void toEntity(ProviderEntity entity,
                                PaymentMethod paymentMethod,
                                String forpagCode,
                                Currency currency) {
        ProviderEntityPaymentMethod w = entity.getPaymentMethod();
        w.setForpag(forpagCode);
        w.setCoddiv(CurrencyColumnCodes.codeOf(currency));

        int numberOfPayments = PaymentConditionsColumnTranslator.numberOfPaymentsColumn(paymentMethod);
        int interval = PaymentConditionsColumnTranslator.intervalColumn(paymentMethod);
        w.setNumpag(numberOfPayments);
        w.setPripag(interval);
        w.setEntpag(PaymentConditionsColumnTranslator.entryIntervalColumn(numberOfPayments, interval));
        w.setDiapag1(PaymentConditionsColumnTranslator.firstPaymentDayColumn(paymentMethod));
        w.setDiapag2(PaymentConditionsColumnTranslator.secondPaymentDayColumn(paymentMethod));
    }

    public static PaymentMethod toDomain(ProviderEntityPaymentMethod pm, String paymentMethodName) {
        Integer intervalDays = PaymentConditionsColumnTranslator.intervalDaysColumn(pm.getPripag());
        Integer numberOfPayments = PaymentConditionsColumnTranslator.numberOfPaymentsColumn(pm.getNumpag());
        return new PaymentMethod(
                MappingUtils.valueObjectOrNull(paymentMethodName, PaymentMethodName::create),
                PaymentConditionsColumnTranslator.paymentDays(pm.getDiapag1(), pm.getDiapag2()),
                // ADR-007 bypass: the interval and the count come from already persisted columns,
                // so a legacy value outside 1..999 is rehydrated verbatim — the read never throws.
                intervalDays == null ? null : new PaymentIntervalDays(intervalDays),
                numberOfPayments == null ? null : new NumberOfPayments(numberOfPayments));
    }
}
