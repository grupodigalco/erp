package com.digalco.erp.shared.infrastructure.external.wingest.postalcodes.entity;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

/**
 * Object Mother for {@link PostalCodesEntity}.
 *
 * <p>Five columns only (the {@code poblacio} table is small). Provides a
 * builder that starts from a "valid baseline" entity with sensible defaults
 * for every NOT NULL field, so each IT scenario only overrides the fields it
 * actually cares about.
 *
 * <p>Post T-C9 the factory is named {@code aValidPostalCodeRow} (not
 * {@code aValidPostalCodeProjection}): the mother builds the JPA entity, not
 * the reference-data projection. Naming reflects what the method returns.
 *
 * <p>Usage:
 * <pre>
 * PostalCodesEntity e = PostalCodesEntityMother.aValidPostalCodeRow()
 *     .withCodpos("15165")
 *     .withPob("A Coruña")
 *     .withProv("A Coruña")
*         .withCountry("España")
 *         .withCodpais("ES")
 *     .build();
 * </pre>
 */
public final class PostalCodesEntityMother {

    private final Map<String, Object> overrides = new HashMap<>();
    private final Map<String, Object> defaults = defaultFieldValues();

    private PostalCodesEntityMother() {
    }

    public static PostalCodesEntityMother aValidPostalCodeRow() {
        return new PostalCodesEntityMother();
    }

    public PostalCodesEntityMother with(String fieldName, Object value) {
        overrides.put(fieldName, value);
        return this;
    }

    public PostalCodesEntityMother withCodpos(String codpos) {
        return with("codpos", codpos);
    }

    public PostalCodesEntityMother withPob(String pob) {
        return with("pob", pob);
    }

    public PostalCodesEntityMother withProv(String prov) {
        return with("prov", prov);
    }

    public PostalCodesEntityMother withCountry(String pais) {
        return with("pais", pais);
    }

    public PostalCodesEntityMother withCodpais(String codpais) {
        return with("codpais", codpais);
    }

    public PostalCodesEntity build() {
        Map<String, Object> merged = new HashMap<>(defaults);
        merged.putAll(overrides);

        PostalCodesEntity e = new PostalCodesEntity();
        for (Map.Entry<String, Object> entry : merged.entrySet()) {
            try {
                Field f = PostalCodesEntity.class.getDeclaredField(entry.getKey());
                f.setAccessible(true);
                f.set(e, entry.getValue());
            } catch (NoSuchFieldException ex) {
                throw new IllegalStateException(
                    "PostalCodesEntityMother references field '" + entry.getKey()
                        + "' which doesn't exist on PostalCodesEntity. "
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
        d.put("codpais", "XX");
        return d;
    }
}
