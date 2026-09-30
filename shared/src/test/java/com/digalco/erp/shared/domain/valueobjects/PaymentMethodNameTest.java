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
 * Unit tests for {@link PaymentMethodName}.
 * <p>
 * The VO mirrors the {@link com.digalco.erp.shared.domain.valueobjects.TradeName}
 * pattern for non-blank enforcement but is nullable through the factory
 * (the field is optional in the DTO).
 */
@DisplayName("PaymentMethodName value object")
class PaymentMethodNameTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("non-blank value is preserved verbatim")
        void nonBlank_preserved() {
            assertThat(PaymentMethodName.create("Recibo 30 días").value())
                    .isEqualTo("Recibo 30 días");
        }

        @Test
        @DisplayName("null is accepted (field is optional)")
        void null_accepted() {
            assertThat(PaymentMethodName.create(null)).isNull();
        }

        @Test
        @DisplayName("two instances with the same value are equal (record semantics)")
        void equality_byValue() {
            PaymentMethodName a = PaymentMethodName.create("Contado");
            PaymentMethodName b = PaymentMethodName.create("Contado");
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }

    @Nested
    @DisplayName("invariant violation")
    class InvalidConstruction {

        @ParameterizedTest(name = "blank value → rejected ({0})")
        @ValueSource(strings = {"", "   ", "\t", "\n"})
        @DisplayName("blank value → InvalidNameException(fieldName=\"paymentMethod\")")
        void blank_rejected(String candidate) {
            assertThatThrownBy(() -> PaymentMethodName.create(candidate))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("paymentMethod"));
        }
    }

    @Nested
    @DisplayName("bypass construction (new PaymentMethodName(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new PaymentMethodName(null) succeeds and preserves null verbatim")
        void acceptsNull() {
            assertThat(new PaymentMethodName(null).value()).isNull();
        }

        @ParameterizedTest(name = "new PaymentMethodName(\"{0}\") succeeds and preserves blank verbatim")
        @ValueSource(strings = {"", "   ", "\t", "\n"})
        void acceptsBlank(String candidate) {
            assertThat(new PaymentMethodName(candidate).value()).isEqualTo(candidate);
        }
    }
}
