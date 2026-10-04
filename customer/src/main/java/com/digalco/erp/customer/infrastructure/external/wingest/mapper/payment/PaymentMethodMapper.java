package com.digalco.erp.customer.infrastructure.external.wingest.mapper.payment;

import com.digalco.erp.customer.domain.valueobjects.CustomerPaymentMethod;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntity;
import com.digalco.erp.customer.infrastructure.external.wingest.entity.CustomerEntityPaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.NumberOfPayments;
import com.digalco.erp.shared.domain.valueobjects.PaymentDay;
import com.digalco.erp.shared.domain.valueobjects.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.PaymentIntervalDays;
import com.digalco.erp.shared.domain.valueobjects.PaymentMethodName;

import java.util.ArrayList;
import java.util.List;

public final class PaymentMethodMapper {

    private PaymentMethodMapper() {
    }

    public static void apply(CustomerEntity entity,
                             CustomerPaymentMethod paymentMethod,
                             String forpagCode) {
        CustomerEntityPaymentMethod w = entity.getPaymentMethod();
        w.setForpag(forpagCode);
        mapPaymentDays(w, paymentMethod.paymentDays());
        mapInstallmentSchedule(w, paymentMethod.intervalDays(), paymentMethod.numberOfPayments());
    }

    public static CustomerPaymentMethod toDomain(CustomerEntityPaymentMethod pm) {
        List<Integer> dayList = new ArrayList<>();
        if (pm.getDiapag1() != null && pm.getDiapag1() != 0) {
            dayList.add(pm.getDiapag1());
        }
        if (pm.getDiapag2() != null && pm.getDiapag2() != 0) {
            dayList.add(pm.getDiapag2());
        }
        PaymentIntervalDays intervalDays = (pm.getPripag() != null && pm.getPripag() != 0)
                ? PaymentIntervalDays.create(pm.getPripag())
                : null;
        NumberOfPayments numberOfPayments = (pm.getNumpag() != null && pm.getNumpag() != 0)
                ? NumberOfPayments.create(pm.getNumpag())
                : null;
        return new CustomerPaymentMethod(
                new PaymentMethodName(""),
                dayList.isEmpty() ? null : PaymentDays.of(dayList),
                intervalDays,
                numberOfPayments);
    }

    private static void mapPaymentDays(CustomerEntityPaymentMethod w, PaymentDays paymentDays) {
        if (paymentDays == null) {
            w.setDiapag1(0);
            w.setDiapag2(0);
            return;
        }
        List<PaymentDay> days = paymentDays.values();
        switch (days.size()) {
            case 0 -> { w.setDiapag1(0); w.setDiapag2(0); }
            case 1 -> { w.setDiapag1(days.get(0).value()); w.setDiapag2(0); }
            case 2 -> { w.setDiapag1(days.get(0).value()); w.setDiapag2(days.get(1).value()); }
            default -> throw new IllegalStateException(
                    "paymentDays.size() > 2 — caught upstream by WingestCustomerGateway guard");
        }
    }

    private static void mapInstallmentSchedule(CustomerEntityPaymentMethod w,
                                                PaymentIntervalDays intervalDays,
                                                NumberOfPayments numberOfPayments) {
        w.setPripag(intervalDays == null ? 0 : intervalDays.value());
        w.setNumpag(numberOfPayments == null ? 0 : numberOfPayments.value());
    }
}