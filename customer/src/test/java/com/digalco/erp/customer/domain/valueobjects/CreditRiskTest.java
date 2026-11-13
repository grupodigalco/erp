package com.digalco.erp.customer.domain.valueobjects;

import com.digalco.erp.customer.domain.exception.InvalidCreditRiskException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("CreditRisk value object")
class CreditRiskTest {

    @Nested
    @DisplayName("valid construction")
    class ValidConstruction {

        @Test
        @DisplayName("boundary 0.00 is accepted (inclusive)")
        void zero_accepted() {
            assertThat(CreditRisk.create(new BigDecimal("0.00")).amount())
                    .isEqualByComparingTo("0.00");
        }

        @Test
        @DisplayName("typical value 1500.00 preserved as 1500.00 (scale 2)")
        void typicalValue_preserved() {
            assertThat(CreditRisk.create(new BigDecimal("1500.00")).amount())
                    .isEqualByComparingTo("1500.00");
        }

        @Test
        @DisplayName("1-decimal input is normalised to scale 2 (1500.5 → 1500.50)")
        void oneDecimal_normalisedToScale2() {
            assertThat(CreditRisk.create(new BigDecimal("1500.5")).amount())
                    .isEqualByComparingTo("1500.50");
        }

        @Test
        @DisplayName("scale-0 input 0 is normalised to 0.00")
        void zeroInput_normalisedToScale2() {
            assertThat(CreditRisk.create(BigDecimal.ZERO).amount())
                    .isEqualByComparingTo("0.00");
        }

        @Test
        @DisplayName("null is accepted (field is optional)")
        void null_accepted() {
            assertThat(CreditRisk.create(null)).isNull();
        }
    }

    @Nested
    @DisplayName("invariant violation")
    class InvalidConstruction {

        @ParameterizedTest(name = "negative value → rejected ({0})")
        @ValueSource(strings = {"-0.01", "-1.00", "-1500.00"})
        @DisplayName("amount < 0 → InvalidCreditRiskException(reason=\"negative\")")
        void negative_rejected(String candidate) {
            assertThatThrownBy(() -> CreditRisk.create(new BigDecimal(candidate)))
                    .isInstanceOf(InvalidCreditRiskException.class)
                    .satisfies(ex -> assertThat(((InvalidCreditRiskException) ex).reason())
                            .isEqualTo("negative"));
        }

        @ParameterizedTest(name = "more than 2 decimals → rejected ({0})")
        @ValueSource(strings = {"1500.001", "1500.555", "0.0001"})
        @DisplayName("scale > 2 → InvalidCreditRiskException(reason=\"scale\")")
        void tooManyDecimals_rejected(String candidate) {
            assertThatThrownBy(() -> CreditRisk.create(new BigDecimal(candidate)))
                    .isInstanceOf(InvalidCreditRiskException.class)
                    .satisfies(ex -> assertThat(((InvalidCreditRiskException) ex).reason())
                            .isEqualTo("scale"));
        }
    }

    @Nested
    @DisplayName("equality (record semantics)")
    class Equality {

        @Test
        @DisplayName("two CreditRisk with the same amount are equal")
        void equality_byValue() {
            CreditRisk a = CreditRisk.create(new BigDecimal("1500.00"));
            CreditRisk b = CreditRisk.create(new BigDecimal("1500.00"));
            assertThat(a).isEqualTo(b);
            assertThat(a.hashCode()).isEqualTo(b.hashCode());
        }

        @Test
        @DisplayName("two CreditRisk with different amounts are not equal")
        void inequality_byValue() {
            assertThat(CreditRisk.create(new BigDecimal("1500.00")))
                    .isNotEqualTo(CreditRisk.create(new BigDecimal("2500.00")));
        }

        @Test
        @DisplayName("equality is numeric: a bypass instance with scale 1 equals a factory instance with scale 2")
        void equality_isNumeric_acrossConstructionPaths() {
            CreditRisk factoryBuilt = CreditRisk.create(new BigDecimal("1500.50"));
            CreditRisk bypassBuilt = new CreditRisk(new BigDecimal("1500.5"));
            assertThat(factoryBuilt).isEqualTo(bypassBuilt);
            assertThat(bypassBuilt).isEqualTo(factoryBuilt);
            assertThat(factoryBuilt.hashCode()).isEqualTo(bypassBuilt.hashCode());
        }
    }

    @Nested
    @DisplayName("bypass construction (new CreditRisk(...))")
    class BypassConstruction {

        @Test
        @DisplayName("new CreditRisk(null) succeeds and wraps null in a non-null instance")
        void acceptsNull() {
            CreditRisk r = new CreditRisk(null);
            assertThat(r).isNotNull();
            assertThat(r.amount()).isNull();
        }

        @Test
        @DisplayName("new CreditRisk(negative) succeeds — bypass preserves negative verbatim")
        void acceptsNegative() {
            CreditRisk r = new CreditRisk(new BigDecimal("-1500.00"));
            assertThat(r.amount()).isEqualByComparingTo(new BigDecimal("-1500.00"));
        }

        @Test
        @DisplayName("new CreditRisk(scale > 2) succeeds — bypass does NOT normalise scale")
        void doesNotNormaliseScale() {
            CreditRisk r = new CreditRisk(new BigDecimal("1500.5"));
            assertThat(r.amount().scale()).isEqualTo(1);
            assertThat(r.amount()).isEqualByComparingTo(new BigDecimal("1500.5"));
        }
    }
}
