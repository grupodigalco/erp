package com.digalco.erp.provider.domain.valueobjects;

import com.digalco.erp.provider.domain.exception.InvalidProviderTypeException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("ProviderType enum")
class ProviderTypeTest {

    @Test
    @DisplayName("declares exactly three values: PROVIDER, CREDITOR, CARRIER")
    void declaresThreeValues() {
        assertThat(ProviderType.values()).containsExactly(
                ProviderType.PROVIDER,
                ProviderType.CREDITOR,
                ProviderType.CARRIER);
    }

    @Nested
    @DisplayName("parse — strict")
    class Parse {

        @ParameterizedTest(name = "parse(\"{0}\") → {0}")
        @EnumSource(ProviderType.class)
        @DisplayName("every constant name is accepted")
        void everyConstantAccepted(ProviderType type) {
            assertThat(ProviderType.parse(type.name())).isEqualTo(type);
        }

        @ParameterizedTest(name = "parse(\"{0}\") → accepted (case-insensitive, trimmed)")
        @ValueSource(strings = {"provider", "PROVIDER", "  Provider  "})
        @DisplayName("the token is trimmed and upper-cased defensively")
        void tokenIsNormalised(String raw) {
            assertThat(ProviderType.parse(raw)).isEqualTo(ProviderType.PROVIDER);
        }

        @Test
        @DisplayName("an unknown token raises InvalidProviderTypeException (a malformed payload)")
        void unknownTokenRejected() {
            assertThatThrownBy(() -> ProviderType.parse("XYZ"))
                    .isInstanceOf(InvalidProviderTypeException.class)
                    .hasMessageContaining("XYZ");
        }

        @Test
        @DisplayName("null raises InvalidProviderTypeException")
        void nullRejected() {
            assertThatThrownBy(() -> ProviderType.parse(null))
                    .isInstanceOf(InvalidProviderTypeException.class);
        }

        @Test
        @DisplayName("a blank token raises InvalidProviderTypeException")
        void blankRejected() {
            assertThatThrownBy(() -> ProviderType.parse("   "))
                    .isInstanceOf(InvalidProviderTypeException.class);
        }
    }

    @Nested
    @DisplayName("findByValue — lenient")
    class FindByValue {

        @Test
        @DisplayName("a known token resolves to its constant")
        void knownTokenResolves() {
            assertThat(ProviderType.findByValue("CREDITOR")).contains(ProviderType.CREDITOR);
        }

        @Test
        @DisplayName("an unknown token resolves to empty (no exception)")
        void unknownTokenIsEmpty() {
            assertThat(ProviderType.findByValue("XYZ")).isEmpty();
        }

        @Test
        @DisplayName("null resolves to empty (no exception)")
        void nullIsEmpty() {
            assertThat(ProviderType.findByValue(null)).isEmpty();
        }
    }
}
