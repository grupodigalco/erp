package com.digalco.erp.shared.infrastructure.external.wingest.entity;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

/**
 * Object Mother for {@link PoblacionEntity}.
 *
 * <p>Five columns only (the {@code poblacio} table is small). Provides a
 * builder that starts from a "valid baseline" entity with sensible defaults
 * for every NOT NULL field, so each IT scenario only overrides the fields it
 * actually cares about.
 *
 * <p>Usage:
 * <pre>
 * PoblacionEntity e = PoblacionEntityMother.aValidPoblacion()
 *     .withCodpos("15165")
 *     .withPob("A Coruña")
 *     .withProv("A Coruña")
 *     .withPais("España")
 *     .withCodpais("ESP")
 *     .build();
 * </pre>
 */
public final class PoblacionEntityMother {

    private final Map<String, Object> overrides = new HashMap<>();
    private final Map<String, Object> defaults = defaultFieldValues();

    private PoblacionEntityMother() {
    }

    public static PoblacionEntityMother aValidPoblacion() {
        return new PoblacionEntityMother();
    }

    public PoblacionEntityMother with(String fieldName, Object value) {
        overrides.put(fieldName, value);
        return this;
    }

    public PoblacionEntityMother withCodpos(String codpos) {
        return with("codpos", codpos);
    }

    public PoblacionEntityMother withPob(String pob) {
        return with("pob", pob);
    }

    public PoblacionEntityMother withProv(String prov) {
        return with("prov", prov);
    }

    public PoblacionEntityMother withPais(String pais) {
        return with("pais", pais);
    }

    public PoblacionEntityMother withCodpais(String codpais) {
        return with("codpais", codpais);
    }

    public PoblacionEntity build() {
        Map<String, Object> merged = new HashMap<>(defaults);
        merged.putAll(overrides);

        PoblacionEntity e = new PoblacionEntity();
        for (Map.Entry<String, Object> entry : merged.entrySet()) {
            try {
                Field f = PoblacionEntity.class.getDeclaredField(entry.getKey());
                f.setAccessible(true);
                f.set(e, entry.getValue());
            } catch (NoSuchFieldException ex) {
                throw new IllegalStateException(
                    "PoblacionEntityMother references field '" + entry.getKey()
                        + "' which doesn't exist on PoblacionEntity. "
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
        d.put("codpos", "00000");
        d.put("pob", "DEFAULT POBLACION");
        d.put("prov", "DEFAULT PROVINCIA");
        d.put("pais", "DEFAULT PAIS");
        d.put("codpais", "XXX");
        return d;
    }
}
