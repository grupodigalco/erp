package com.digalco.erp.shared.domain.valueobjects;

import com.digalco.erp.shared.domain.exception.InvalidCodeException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Code value object")
class CodeTest {

    @Nested
    @DisplayName("validated creation (create)")
    class ValidatedCreation {

        @Test
        @DisplayName("value=1 is accepted")
        void value1_accepted() {
            assertThat(Code.create(1).value()).isEqualTo(1);
        }

        @Test
        @DisplayName("value=42 is accepted")
        void value42_accepted() {
            assertThat(Code.create(42).value()).isEqualTo(42);
        }

        @Test
        @DisplayName("value=Integer.MAX_VALUE is accepted")
        void maxInt_accepted() {
            assertThat(Code.create(Integer.MAX_VALUE).value()).isEqualTo(Integer.MAX_VALUE);
        }

        @Test
        @DisplayName("Two Code.create instances with the same value are equal (record semantics)")
        void equality_byValue() {
            assertThat(Code.create(42)).isEqualTo(Code.create(42));
            assertThat(Code.create(42).hashCode()).isEqualTo(Code.create(42).hashCode());
        }
    }

    @Nested
    @DisplayName("create invariant violations")
    class CreateInvariantViolations {

        @Test
        @DisplayName("value=0 throws InvalidCodeException")
        void zero_rejected() {
            assertThatThrownBy(() -> Code.create(0))
                    .isInstanceOf(InvalidCodeException.class);
        }

        @Test
        @DisplayName("value=-1 throws InvalidCodeException")
        void negativeOne_rejected() {
            assertThatThrownBy(() -> Code.create(-1))
                    .isInstanceOf(InvalidCodeException.class);
        }

        @Test
        @DisplayName("value=-5 throws InvalidCodeException and carries payload")
        void negativeFive_rejected_carriesPayload() {
            assertThatThrownBy(() -> Code.create(-5))
                    .isInstanceOf(InvalidCodeException.class)
                    .satisfies(ex -> assertThat(((InvalidCodeException) ex).value())
                            .isEqualTo(-5));
        }

        @Test
        @DisplayName("value=Integer.MIN_VALUE throws InvalidCodeException")
        void minInt_rejected() {
            assertThatThrownBy(() -> Code.create(Integer.MIN_VALUE))
                    .isInstanceOf(InvalidCodeException.class);
        }
    }

    @Nested
    @DisplayName("bypass construction (new Code(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new Code(0) succeeds and preserves zero verbatim")
        void acceptsZero() {
            assertThat(new Code(0).value()).isZero();
        }

        @Test
        @DisplayName("new Code(-1) succeeds and preserves negative verbatim")
        void acceptsNegative() {
            assertThat(new Code(-1).value()).isEqualTo(-1);
        }

        @Test
        @DisplayName("new Code(Integer.MIN_VALUE) succeeds and preserves min verbatim")
        void acceptsMinInt() {
            assertThat(new Code(Integer.MIN_VALUE).value()).isEqualTo(Integer.MIN_VALUE);
        }
    }
}