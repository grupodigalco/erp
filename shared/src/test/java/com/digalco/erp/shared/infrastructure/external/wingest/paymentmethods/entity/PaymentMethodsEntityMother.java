package com.digalco.erp.shared.infrastructure.external.wingest.paymentmethods.entity;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

/**
 * Object Mother for {@link PaymentMethodsEntity}.
 *
 * <p>Three columns only (the {@code forpag} table exposes {@code FORPAG},
 * {@code DES}, and {@code RECIMP} to the bridge; {@code uts}, {@code TS},
 * and {@code IDRECNO} are deliberately excluded per REQ-PML-7).
 *
 * <p>Provides a builder that starts from a "valid baseline" entity with
 * sensible defaults for every NOT NULL field, so each IT scenario only
 * overrides the columns it actually cares about.
 *
 * <p>Usage:
 * <pre>
 * PaymentMethodsEntity e = PaymentMethodsEntityMother.aValidPaymentMethodRow()
 *     .withForpag("00")
 *     .withDes("30-day Receipt")
 *     .withRecimp(true)
 *     .build();
 * </pre>
 */
public final class PaymentMethodsEntityMother {

    private final Map<String, Object> overrides = new HashMap<>();
    private final Map<String, Object> defaults = defaultFieldValues();

    private PaymentMethodsEntityMother() {
    }

    public static PaymentMethodsEntityMother aValidPaymentMethodRow() {
        return new PaymentMethodsEntityMother();
    }

    public PaymentMethodsEntityMother with(String fieldName, Object value) {
        overrides.put(fieldName, value);
        return this;
    }

    public PaymentMethodsEntityMother withForpag(String forpag) {
        return with("forpag", forpag);
    }

    public PaymentMethodsEntityMother withDes(String des) {
        return with("des", des);
    }

    public PaymentMethodsEntityMother withRecimp(boolean recimp) {
        return with("recimp", recimp);
    }

    public PaymentMethodsEntity build() {
        Map<String, Object> merged = new HashMap<>(defaults);
        merged.putAll(overrides);

        PaymentMethodsEntity e = new PaymentMethodsEntity();
        for (Map.Entry<String, Object> entry : merged.entrySet()) {
            try {
                Field f = PaymentMethodsEntity.class.getDeclaredField(entry.getKey());
                f.setAccessible(true);
                f.set(e, entry.getValue());
            } catch (NoSuchFieldException ex) {
                throw new IllegalStateException(
                    "PaymentMethodsEntityMother references field '" + entry.getKey()
                        + "' which doesn't exist on PaymentMethodsEntity. "
                        + "Update the defaults map when fields are added/renamed.",
                    ex);
            } catch (IllegalAccessException ex) {
                throw new IllegalStateException("Cannot set field " + entry.getKey(), ex);
            }
        }
        return e;
    }

    private static Map<String, Object> defaultFieldValues() {
        Map<String, Object> d = new HashMap<>();
        d.put("forpag", "00");
        d.put("des", "DEFAULT PAYMENT METHOD");
        d.put("recimp", false);
        return d;
    }
}
