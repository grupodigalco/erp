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
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("value=1 is accepted")
        void value1_accepted() {
            Code c = new Code(1);
            assertThat(c.value()).isEqualTo(1);
        }

        @Test
        @DisplayName("value=42 is accepted via canonical constructor")
        void value42_accepted() {
            Code c = new Code(42);
            assertThat(c.value()).isEqualTo(42);
        }

        @Test
        @DisplayName("value=Integer.MAX_VALUE is accepted")
        void maxInt_accepted() {
            Code c = new Code(Integer.MAX_VALUE);
            assertThat(c.value()).isEqualTo(Integer.MAX_VALUE);
        }

        @Test
        @DisplayName("Code.create(value) factory mirrors the constructor")
        void ofFactory_accepted() {
            Code c = Code.create(7);
            assertThat(c.value()).isEqualTo(7);
        }
    }

    @Nested
    @DisplayName("invariant violations")
    class InvariantViolations {

        @Test
        @DisplayName("value=0 throws InvalidCodeException")
        void zero_rejected() {
            assertThatThrownBy(() -> new Code(0))
                    .isInstanceOf(InvalidCodeException.class);
        }

        @Test
        @DisplayName("value=-1 throws InvalidCodeException")
        void negativeOne_rejected() {
            assertThatThrownBy(() -> new Code(-1))
                    .isInstanceOf(InvalidCodeException.class);
        }

        @Test
        @DisplayName("value=-5 throws InvalidCodeException and carries payload")
        void negativeFive_rejected_carriesPayload() {
            assertThatThrownBy(() -> new Code(-5))
                    .isInstanceOf(InvalidCodeException.class)
                    .satisfies(ex -> assertThat(((InvalidCodeException) ex).value())
                            .isEqualTo(-5));
        }

        @Test
        @DisplayName("value=Integer.MIN_VALUE throws InvalidCodeException")
        void minInt_rejected() {
            assertThatThrownBy(() -> new Code(Integer.MIN_VALUE))
                    .isInstanceOf(InvalidCodeException.class);
        }
    }

    @Test
    @DisplayName("Two Code instances with the same value are equal (record semantics)")
    void equality_byValue() {
        assertThat(new Code(42)).isEqualTo(Code.create(42));
        assertThat(new Code(42).hashCode()).isEqualTo(Code.create(42).hashCode());
    }
}
