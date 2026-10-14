package com.digalco.erp.provider.infrastructure.erp.wingest.mapper.payment;

import com.digalco.erp.provider.infrastructure.erp.wingest.entity.ProviderEntityPaymentMethod;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDay;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;

import java.util.ArrayList;
import java.util.List;

public final class ProviderPaymentDaysColumnTranslator {

    private ProviderPaymentDaysColumnTranslator() {
    }

    public static void toColumn(ProviderEntityPaymentMethod w, PaymentDays paymentDays) {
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
                    "paymentDays.size() > 2 — caught upstream by WingestProviderGateway guard");
        }
    }

    public static PaymentDays toDomain(ProviderEntityPaymentMethod pm) {
        List<Integer> dayList = new ArrayList<>();
        if (pm.getDiapag1() != null && pm.getDiapag1() != 0) {
            dayList.add(pm.getDiapag1());
        }
        if (pm.getDiapag2() != null && pm.getDiapag2() != 0) {
            dayList.add(pm.getDiapag2());
        }
        return dayList.isEmpty() ? null : PaymentDays.of(dayList);
    }
}
