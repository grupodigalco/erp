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
        ProviderPaymentDaysColumnTranslator.toColumn(w, paymentMethod.paymentDays());

        PaymentIntervalDays interval = paymentMethod.intervalDays();
        w.setPripag(interval == null ? 0 : interval.value());

        NumberOfPayments numberOfPayments = paymentMethod.numberOfPayments();
        w.setNumpag(numberOfPayments == null ? 0 : numberOfPayments.value());

        int entpag = (numberOfPayments != null && numberOfPayments.value() > 1)
                ? (interval != null ? interval.value() : 0)
                : 0;
        w.setEntpag(entpag);
    }

    public static PaymentMethod toDomain(ProviderEntityPaymentMethod pm, String paymentMethodName) {
        return new PaymentMethod(
                MappingUtils.valueObjectOrNull(paymentMethodName, PaymentMethodName::create),
                ProviderPaymentDaysColumnTranslator.toDomain(pm),
                (pm.getPripag() != null && pm.getPripag() != 0) ? PaymentIntervalDays.create(pm.getPripag()) : null,
                (pm.getNumpag() != null && pm.getNumpag() != 0) ? NumberOfPayments.create(pm.getNumpag()) : null);
    }
}
