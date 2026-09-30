package com.digalco.erp.shared.infrastructure.external.projection;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PaymentMethodProjection}.
 * <p>
 * Pure record contract tests &mdash; no Spring, no JPA, no Mockito. The
 * projection is a value carrier with no behaviour of its own; this test
 * pins the shape (component order, types, additive-widening guarantee)
 * that downstream consumers (C3 use case, future RF-4/5/7/8 sync flows)
 * rely on.
 * <p>
 * Maps to REQ-PML-4 (projection shape: exactly 3 components in documented
 * order) and REQ-PML-7 (no setters; record immutability is the type-level
 * enforcement).
 */
@DisplayName("PaymentMethodProjection (record contract)")
class PaymentMethodProjectionTest {

    @Nested
    @DisplayName("record contract")
    class RecordContract {

        @Test
        @DisplayName("exposes exactly three accessors with the documented types and names")
        void recordHoldsExactlyTheThreeComponents() {
            PaymentMethodProjection p = new PaymentMethodProjection("00", "30-day Receipt", true);

            // Each accessor returns the constructor argument verbatim.
            assertThat(p.forpag()).isEqualTo("00");
            assertThat(p.des()).isEqualTo("30-day Receipt");
            assertThat(p.recimp()).isEqualTo(true);

            // Reflection-level check: exactly three record components, in this
            // exact (name, type) tuple. Locks the shape so accidental field
            // additions fail this test.
            RecordComponent[] components = PaymentMethodProjection.class.getRecordComponents();
            assertThat(components)
                    .extracting(RecordComponent::getName)
                    .containsExactly("forpag", "des", "recimp");

            assertThat(components)
                    .extracting(c -> c.getType().getSimpleName())
                    .containsExactly("String", "String", "boolean");
        }

        @Test
        @DisplayName("is immutable: no setters, canonical equals/hashCode/toString")
        void recordIsImmutable() {
            PaymentMethodProjection a = new PaymentMethodProjection("00", "30-day Receipt", true);
            PaymentMethodProjection b = new PaymentMethodProjection("00", "30-day Receipt", true);
            PaymentMethodProjection c = new PaymentMethodProjection("01", "Bank transfer", false);

            // Canonical equals / hashCode contract (record-generated).
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
            assertThat(a).isNotEqualTo(c);

            // No setters — methods named "set*" must not exist on the record class.
            List<String> setterNames = Arrays.stream(PaymentMethodProjection.class.getDeclaredMethods())
                    .map(java.lang.reflect.Method::getName)
                    .filter(name -> name.startsWith("set"))
                    .toList();
            assertThat(setterNames)
                    .as("record must not expose setters (REQ-PML-7 immutability)")
                    .isEmpty();

            // Canonical toString contains all three component names (record-generated).
            String rendered = a.toString();
            assertThat(rendered)
                    .contains("forpag")
                    .contains("des")
                    .contains("recimp");
        }

        @Test
        @DisplayName("component order is forpag, des, recimp — documented by REQ-PML-4 row 1")
        void fieldOrderIsDocumented() {
            // Reflection-based assertion: components are returned in declaration order.
            // A future maintainer who reorders the record header will break this test.
            RecordComponent[] components = PaymentMethodProjection.class.getRecordComponents();

            assertThat(components[0].getName()).isEqualTo("forpag");
            assertThat(components[1].getName()).isEqualTo("des");
            assertThat(components[2].getName()).isEqualTo("recimp");
        }

        @Test
        @DisplayName("widening the record later is non-breaking — current 3-component shape stays stable")
        void wideningIsAdditive() {
            // REQ-PML-4 row 2: "widening the record later ... SHALL be a non-breaking
            // change ... because record components are accessed by name." The forward-
            // compat guarantee is structural: existing callers depend on these three
            // component names. We pin them here so a refactor cannot silently rename.
            String[] requiredComponentNames = {"forpag", "des", "recimp"};
            List<String> actualNames = Arrays.stream(PaymentMethodProjection.class.getRecordComponents())
                    .map(RecordComponent::getName)
                    .toList();

            assertThat(actualNames).contains(requiredComponentNames);
        }
    }
}