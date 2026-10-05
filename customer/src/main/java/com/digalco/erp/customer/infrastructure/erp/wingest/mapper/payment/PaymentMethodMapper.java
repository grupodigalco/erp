package com.digalco.erp.customer.infrastructure.erp.wingest.mapper.payment;

import com.digalco.erp.customer.domain.valueobjects.CustomerPaymentMethod;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.erp.wingest.entity.CustomerEntityPaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethodName;

public final class PaymentMethodMapper {

    private PaymentMethodMapper() {
    }

    public static void toEntity(CustomerEntity entity,
                                CustomerPaymentMethod paymentMethod,
                                String forpagCode) {
        CustomerEntityPaymentMethod w = entity.getPaymentMethod();
        w.setForpag(forpagCode);
        PaymentDaysColumnTranslator.toColumn(w, paymentMethod.paymentDays());

        PaymentIntervalDays interval = paymentMethod.intervalDays();
        w.setPripag(interval == null ? 0 : interval.value());

        NumberOfPayments numberOfPayments = paymentMethod.numberOfPayments();
        w.setNumpag(numberOfPayments == null ? 0 : numberOfPayments.value());
    }

    public static CustomerPaymentMethod toDomain(CustomerEntityPaymentMethod pm) {
        return new CustomerPaymentMethod(
                new PaymentMethodName(""),
                PaymentDaysColumnTranslator.toDomain(pm),
                (pm.getPripag() != null && pm.getPripag() != 0) ? PaymentIntervalDays.create(pm.getPripag()) : null,
                (pm.getNumpag() != null && pm.getNumpag() != 0) ? NumberOfPayments.create(pm.getNumpag()) : null);
    }
}