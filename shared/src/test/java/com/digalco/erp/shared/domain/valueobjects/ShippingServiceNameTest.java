package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidNameException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ShippingServiceName}.
 * <p>
 * The VO mirrors the {@link PaymentMethodName} pattern: nullable
 * through the factory, non-blank when present.
 */
@DisplayName("ShippingServiceName value object")
class ShippingServiceNameTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("non-blank value is preserved verbatim")
        void nonBlank_preserved() {
            assertThat(ShippingServiceName.create("Servicio Normal").value())
                    .isEqualTo("Servicio Normal");
        }

        @Test
        @DisplayName("null is accepted (field is optional)")
        void null_accepted() {
            assertThat(ShippingServiceName.create(null)).isNull();
        }

        @Test
        @DisplayName("two instances with the same value are equal (record semantics)")
        void equality_byValue() {
            ShippingServiceName a = ShippingServiceName.create("Urgente");
            ShippingServiceName b = ShippingServiceName.create("Urgente");
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }

    @Nested
    @DisplayName("invariant violation")
    class InvalidConstruction {

        @ParameterizedTest(name = "blank value → rejected ({0})")
        @ValueSource(strings = {"", "   ", "\n"})
        @DisplayName("blank value → InvalidNameException(fieldName=\"shippingService\")")
        void blank_rejected(String candidate) {
            assertThatThrownBy(() -> ShippingServiceName.create(candidate))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("shippingService"));
        }
    }

    @Nested
    @DisplayName("bypass construction (new ShippingServiceName(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new ShippingServiceName(null) succeeds and preserves null verbatim")
        void acceptsNull() {
            assertThat(new ShippingServiceName(null).value()).isNull();
        }

        @ParameterizedTest(name = "new ShippingServiceName(\"{0}\") succeeds and preserves blank verbatim")
        @ValueSource(strings = {"", "   ", "\n"})
        void acceptsBlank(String candidate) {
            assertThat(new ShippingServiceName(candidate).value()).isEqualTo(candidate);
        }
    }
}
