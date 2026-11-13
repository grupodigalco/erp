package com.digalco.erp.catalog.domain.entities;

import com.digalco.erp.catalog.domain.valueobjects.Category;
import com.digalco.erp.catalog.domain.valueobjects.ProductName;
import com.digalco.erp.shared.domain.valueobjects.fiscal.IntrastatCode;
import com.digalco.erp.shared.domain.valueobjects.identity.ProductSku;
import com.digalco.erp.shared.domain.valueobjects.temporal.WarrantyDays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Product strong typing guard")
class ProductStrongTypingTest {

    // description and notes are free text persisted in COMENTAR / COMENTAR2 (varchar(MAX))
    // with no business invariant: a value object over them would validate nothing, which is
    // the decorative factory antipattern of ADR-007 §1. They stay raw String, deliberately.
    private static final Set<String> FREE_TEXT_COMPONENTS = Set.of("description", "notes");

    private static List<Field> components() {
        return Arrays.stream(Product.class.getDeclaredFields())
                .filter(field -> !field.isSynthetic())
                .toList();
    }

    @Test
    @DisplayName("every business attribute is a typed value: no component is a raw String")
    void every_business_attribute_is_a_typed_value() {
        List<String> rawStringComponents = components().stream()
                .filter(field -> field.getType() == String.class)
                .map(Field::getName)
                .filter(name -> !FREE_TEXT_COMPONENTS.contains(name))
                .toList();

        assertThat(rawStringComponents).isEmpty();
    }

    @Test
    @DisplayName("description and notes are the only String components: a new raw String attribute breaks this")
    void description_and_notes_are_the_only_string_components() {
        List<String> stringComponents = components().stream()
                .filter(field -> field.getType() == String.class)
                .map(Field::getName)
                .sorted()
                .toList();

        assertThat(stringComponents).containsExactly("description", "notes");
    }

    @Test
    @DisplayName("every value object component exposes a public canonical constructor: the bypass exists")
    void every_value_object_component_exposes_a_public_canonical_constructor() {
        List<Class<?>> valueObjectComponents = components().stream()
                .map(Field::getType)
                .filter(type -> type.isRecord())
                .distinct()
                .toList();

        assertThat(valueObjectComponents)
                .containsExactlyInAnyOrder(ProductSku.class, ProductName.class, WarrantyDays.class,
                        Category.class, IntrastatCode.class);

        for (Class<?> valueObject : valueObjectComponents) {
            Constructor<?> canonical = canonicalConstructorOf(valueObject);

            assertThat(java.lang.reflect.Modifier.isPublic(canonical.getModifiers()))
                    .as("%s must expose a public canonical constructor so the read path can bypass it",
                            valueObject.getSimpleName())
                    .isTrue();
        }
    }

    private static Constructor<?> canonicalConstructorOf(Class<?> recordType) {
        RecordComponent[] components = recordType.getRecordComponents();
        Class<?>[] parameterTypes = Arrays.stream(components)
                .map(RecordComponent::getType)
                .toArray(Class<?>[]::new);
        try {
            return recordType.getDeclaredConstructor(parameterTypes);
        } catch (NoSuchMethodException ex) {
            throw new AssertionError(recordType.getSimpleName() + " has no canonical constructor", ex);
        }
    }
}
