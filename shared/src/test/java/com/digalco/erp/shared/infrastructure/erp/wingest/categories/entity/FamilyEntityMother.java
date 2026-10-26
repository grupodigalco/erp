package com.digalco.erp.shared.infrastructure.erp.wingest.categories.entity;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

public final class FamilyEntityMother {

    private final Map<String, Object> overrides = new HashMap<>();
    private final Map<String, Object> defaults = defaultFieldValues();

    private FamilyEntityMother() {
    }

    public static FamilyEntityMother aValidFamilyRow() {
        return new FamilyEntityMother();
    }

    public FamilyEntityMother with(String fieldName, Object value) {
        overrides.put(fieldName, value);
        return this;
    }

    public FamilyEntityMother withCodfam(String codfam) {
        return with("codfam", codfam);
    }

    public FamilyEntityMother withDes(String des) {
        return with("des", des);
    }

    public FamilyEntityMother withDesadi(String desadi) {
        return with("desadi", desadi);
    }

    public FamilyEntity build() {
        Map<String, Object> merged = new HashMap<>(defaults);
        merged.putAll(overrides);

        FamilyEntity e = new FamilyEntity();
        for (Map.Entry<String, Object> entry : merged.entrySet()) {
            try {
                Field f = FamilyEntity.class.getDeclaredField(entry.getKey());
                f.setAccessible(true);
                f.set(e, entry.getValue());
            } catch (NoSuchFieldException ex) {
                throw new IllegalStateException(
                    "FamilyEntityMother references field '" + entry.getKey()
                        + "' which doesn't exist on FamilyEntity. "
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
        d.put("codfam", "00001");
        d.put("des", "DEFAULT FAMILY");
        d.put("desadi", "DEFAULT CATEGORY TEXT");
        return d;
    }
}
