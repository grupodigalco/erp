package com.digalco.erp.provider.domain.valueobjects;

import com.digalco.erp.provider.domain.exception.InvalidIsoStatusException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("IsoStatus enum")
class IsoStatusTest {

    @Test
    @DisplayName("declares exactly six values in declaration order")
    void declaresSixValues() {
        assertThat(IsoStatus.values()).containsExactly(
                IsoStatus.NONE,
                IsoStatus.CERTIFICATE_APPROVED,
                IsoStatus.HISTORY_APPROVED,
                IsoStatus.TRIAL_APPROVED,
                IsoStatus.REJECTED_APPROVED,
                IsoStatus.REJECTED);
    }

    @Nested
    @DisplayName("parse — strict")
    class Parse {

        @ParameterizedTest(name = "parse(\"{0}\") → {0}")
        @EnumSource(IsoStatus.class)
        @DisplayName("every constant name is accepted")
        void everyConstantAccepted(IsoStatus status) {
            assertThat(IsoStatus.parse(status.name())).isEqualTo(status);
        }

        @ParameterizedTest(name = "parse(\"{0}\") → accepted (case-insensitive, trimmed)")
        @ValueSource(strings = {"none", "NONE", "  None  "})
        @DisplayName("the token is trimmed and upper-cased defensively")
        void tokenIsNormalised(String raw) {
            assertThat(IsoStatus.parse(raw)).isEqualTo(IsoStatus.NONE);
        }

        @Test
        @DisplayName("an unknown token raises InvalidIsoStatusException (a malformed payload)")
        void unknownTokenRejected() {
            assertThatThrownBy(() -> IsoStatus.parse("FOO"))
                    .isInstanceOf(InvalidIsoStatusException.class)
                    .hasMessageContaining("FOO");
        }

        @Test
        @DisplayName("null raises InvalidIsoStatusException")
        void nullRejected() {
            assertThatThrownBy(() -> IsoStatus.parse(null))
                    .isInstanceOf(InvalidIsoStatusException.class);
        }

        @Test
        @DisplayName("a blank token raises InvalidIsoStatusException")
        void blankRejected() {
            assertThatThrownBy(() -> IsoStatus.parse("   "))
                    .isInstanceOf(InvalidIsoStatusException.class);
        }
    }

    @Nested
    @DisplayName("findByValue — lenient")
    class FindByValue {

        @Test
        @DisplayName("a known token resolves to its constant")
        void knownTokenResolves() {
            assertThat(IsoStatus.findByValue("CERTIFICATE_APPROVED")).contains(IsoStatus.CERTIFICATE_APPROVED);
        }

        @Test
        @DisplayName("an unknown token resolves to empty (no exception)")
        void unknownTokenIsEmpty() {
            assertThat(IsoStatus.findByValue("FOO")).isEmpty();
        }

        @Test
        @DisplayName("null resolves to empty (no exception)")
        void nullIsEmpty() {
            assertThat(IsoStatus.findByValue(null)).isEmpty();
        }
    }
}
