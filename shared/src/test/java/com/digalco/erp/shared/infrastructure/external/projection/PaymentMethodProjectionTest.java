package com.digalco.erp.shared.infrastructure.external.projection;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("PaymentMethodProjection (record contract)")
class PaymentMethodProjectionTest {

    @Nested
    @DisplayName("record contract")
    class RecordContract {

        @Test
        @DisplayName("exposes exactly three accessors with the documented types and names")
        void recordHoldsExactlyTheThreeComponents() {
            PaymentMethodProjection p = new PaymentMethodProjection("00", "30-day Receipt", true);

            assertThat(p.forpag()).isEqualTo("00");
            assertThat(p.des()).isEqualTo("30-day Receipt");
            assertThat(p.recimp()).isEqualTo(true);

            // Reflection-level check: locks the shape so accidental field additions fail.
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

            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
            assertThat(a).isNotEqualTo(c);

            List<String> setterNames = Arrays.stream(PaymentMethodProjection.class.getDeclaredMethods())
                    .map(java.lang.reflect.Method::getName)
                    .filter(name -> name.startsWith("set"))
                    .toList();
            assertThat(setterNames)
                    .as("record must not expose setters (REQ-PML-7 immutability)")
                    .isEmpty();

            String rendered = a.toString();
            assertThat(rendered)
                    .contains("forpag")
                    .contains("des")
                    .contains("recimp");
        }

        @Test
        @DisplayName("component order is forpag, des, recimp — documented by REQ-PML-4 row 1")
        void fieldOrderIsDocumented() {
            RecordComponent[] components = PaymentMethodProjection.class.getRecordComponents();

            assertThat(components[0].getName()).isEqualTo("forpag");
            assertThat(components[1].getName()).isEqualTo("des");
            assertThat(components[2].getName()).isEqualTo("recimp");
        }

        @Test
        @DisplayName("widening the record later is non-breaking — current 3-component shape stays stable")
        void wideningIsAdditive() {
            // Pin the component names so a refactor cannot silently rename them.
            String[] requiredComponentNames = {"forpag", "des", "recimp"};
            List<String> actualNames = Arrays.stream(PaymentMethodProjection.class.getRecordComponents())
                    .map(RecordComponent::getName)
                    .toList();

            assertThat(actualNames).contains(requiredComponentNames);
        }
    }
}