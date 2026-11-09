package com.digalco.erp.shared.infrastructure.erp.wingest.paymentmethods.mapper;

import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDay;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentDays;
import com.digalco.erp.shared.domain.valueobjects.payment.PaymentMethod;

import java.util.ArrayList;
import java.util.List;

public final class PaymentConditionsColumnTranslator {

    public static final int MAX_PAYMENT_DAY_COLUMNS = 2;

    private PaymentConditionsColumnTranslator() {
    }

    public static int numberOfPaymentsColumn(PaymentMethod paymentMethod) {
        if (paymentMethod == null || paymentMethod.numberOfPayments() == null) {
            return 0;
        }
        return paymentMethod.numberOfPayments().value();
    }

    // A null or zero PRIPAG column means "not informed": the domain carries the absence.
    public static Integer intervalDaysColumn(Integer pripag) {
        return (pripag == null || pripag == 0) ? null : pripag;
    }

    // A null or zero NUMPAG column means "not informed": the domain carries the absence.
    public static Integer numberOfPaymentsColumn(Integer numpag) {
        return (numpag == null || numpag == 0) ? null : numpag;
    }

    public static int intervalColumn(PaymentMethod paymentMethod) {
        if (paymentMethod == null || paymentMethod.intervalDays() == null) {
            return 0;
        }
        return paymentMethod.intervalDays().value();
    }

    // The interval only paces a payment plan: a single payment has no interval.
    public static int entryIntervalColumn(int numberOfPaymentsColumn, int intervalColumn) {
        return numberOfPaymentsColumn > 1 ? intervalColumn : 0;
    }

    public static int firstPaymentDayColumn(PaymentMethod paymentMethod) {
        List<PaymentDay> days = paymentDaysOf(paymentMethod);
        return days.isEmpty() ? 0 : days.get(0).value();
    }

    public static int secondPaymentDayColumn(PaymentMethod paymentMethod) {
        List<PaymentDay> days = paymentDaysOf(paymentMethod);
        return days.size() < 2 ? 0 : days.get(1).value();
    }

    public static PaymentDays paymentDays(Integer firstDayColumn, Integer secondDayColumn) {
        List<Integer> raw = new ArrayList<>(MAX_PAYMENT_DAY_COLUMNS);
        if (firstDayColumn != null && firstDayColumn != 0) {
            raw.add(firstDayColumn);
        }
        if (secondDayColumn != null && secondDayColumn != 0) {
            raw.add(secondDayColumn);
        }
        if (raw.isEmpty()) {
            return null;
        }
        return PaymentDays.of(raw);
    }

    // The column pair holds at most two payment days: the guard against more than two days is
    // the responsibility of the adapter, but the column pair can never carry a third day.
    private static List<PaymentDay> paymentDaysOf(PaymentMethod paymentMethod) {
        if (paymentMethod == null || paymentMethod.paymentDays() == null) {
            return List.of();
        }
        List<PaymentDay> days = paymentMethod.paymentDays().values();
        if (days.size() > MAX_PAYMENT_DAY_COLUMNS) {
            throw new IllegalStateException(
                    "paymentDays.size() > 2 — the Wingest payment-day columns hold at most two days");
        }
        return days;
    }
}
