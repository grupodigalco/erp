package com.digalco.erp.testsupport.ddl;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

public record JpaColumnMapping(String name, boolean nullable, int length, int precision, int scale,
                               Class<?> javaType, boolean identifier, GenerationType generatedValue) {

    public static JpaColumnMapping of(Field field) {
        Column column = field.getAnnotation(Column.class);
        if (column == null) {
            throw new IllegalStateException("the field " + field.getName() + " has no @Column mapping");
        }
        GeneratedValue generatedValue = field.getAnnotation(GeneratedValue.class);
        return new JpaColumnMapping(column.name(), column.nullable(), column.length(), column.precision(),
                column.scale(), field.getType(), field.isAnnotationPresent(Id.class),
                generatedValue == null ? null : generatedValue.strategy());
    }

    // Every column the entity maps: its own fields and the fields of its @Embedded and
    // @EmbeddedId groups.
    public static List<JpaColumnMapping> ofEntity(Class<?> entityType) {
        List<JpaColumnMapping> mappings = new ArrayList<>();
        collectColumns(entityType, mappings);
        for (Class<?> embedded : embeddedTypes(entityType)) {
            collectColumns(embedded, mappings);
        }
        return List.copyOf(mappings);
    }

    // The types of the @Embedded and @EmbeddedId groups of the entity.
    public static List<Class<?>> embeddedTypes(Class<?> entityType) {
        List<Class<?>> embedded = new ArrayList<>();
        for (Field field : entityType.getDeclaredFields()) {
            if (field.isAnnotationPresent(Embedded.class) || field.isAnnotationPresent(EmbeddedId.class)) {
                embedded.add(field.getType());
            }
        }
        return List.copyOf(embedded);
    }

    private static void collectColumns(Class<?> type, List<JpaColumnMapping> mappings) {
        for (Field field : type.getDeclaredFields()) {
            if (field.isAnnotationPresent(Column.class)) {
                mappings.add(of(field));
            }
        }
    }
}
