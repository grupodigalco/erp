package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.shared.domain.valueobjects.name.InvalidNameException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("CustomerTypeName value object")
class CustomerTypeNameTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("non-blank value is preserved verbatim")
        void nonBlank_preserved() {
            assertThat(CustomerTypeName.create("Cliente Final").value())
                    .isEqualTo("Cliente Final");
        }

        @Test
        @DisplayName("the surrounding spaces of the value are trimmed")
        void value_isTrimmed() {
            assertThat(CustomerTypeName.create("  Cliente Final  ").value())
                    .isEqualTo("Cliente Final");
        }

        @Test
        @DisplayName("null is accepted (field is optional)")
        void null_accepted() {
            assertThat(CustomerTypeName.create(null)).isNull();
        }

        @Test
        @DisplayName("two instances with the same value are equal (record semantics)")
        void equality_byValue() {
            CustomerTypeName a = CustomerTypeName.create("Distribuidor");
            CustomerTypeName b = CustomerTypeName.create("Distribuidor");
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }
    }

    @Nested
    @DisplayName("invariant violation")
    class InvalidConstruction {

        @ParameterizedTest(name = "blank value → rejected ({0})")
        @ValueSource(strings = {"", "   ", "\t"})
        @DisplayName("blank value → InvalidNameException(fieldName=\"customerType\")")
        void blank_rejected(String candidate) {
            assertThatThrownBy(() -> CustomerTypeName.create(candidate))
                    .isInstanceOf(InvalidNameException.class)
                    .satisfies(ex -> assertThat(((InvalidNameException) ex).fieldName())
                            .isEqualTo("customerType"));
        }
    }

    @Nested
    @DisplayName("bypass construction (new CustomerTypeName(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new CustomerTypeName(null) succeeds and preserves null verbatim")
        void acceptsNull() {
            assertThat(new CustomerTypeName(null).value()).isNull();
        }

        @ParameterizedTest(name = "new CustomerTypeName(\"{0}\") succeeds and preserves blank verbatim")
        @ValueSource(strings = {"", "   ", "\t"})
        void acceptsBlank(String candidate) {
            assertThat(new CustomerTypeName(candidate).value()).isEqualTo(candidate);
        }
    }
}
